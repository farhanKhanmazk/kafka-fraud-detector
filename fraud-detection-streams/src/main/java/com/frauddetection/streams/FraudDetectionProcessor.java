package com.frauddetection.streams;

import com.frauddetection.common.model.FraudReason;
import com.frauddetection.common.model.Transaction;
import com.frauddetection.common.serde.JsonSerde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorSupplier;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.StoreBuilder;
import org.apache.kafka.streams.state.Stores;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Runs every fraud rule on each transaction.
 *
 * <p>For each card it keeps a short history of recent transactions in a fault-tolerant
 * state store. Kafka Streams backs the store with a changelog topic, so the history
 * survives restarts and moves with the partition when the app scales out.
 */
public class FraudDetectionProcessor implements FixedKeyProcessor<String, Transaction, ScoredTransaction> {

    public static final String STORE_NAME = "card-history-store";

    private static final Logger log = LoggerFactory.getLogger(FraudDetectionProcessor.class);

    private final FraudRules rules;
    private FixedKeyProcessorContext<String, ScoredTransaction> context;
    private KeyValueStore<String, CardHistory> store;

    public FraudDetectionProcessor(FraudRules rules) {
        this.rules = rules;
    }

    /** Creates the processor and registers the state store it needs. */
    public static FixedKeyProcessorSupplier<String, Transaction, ScoredTransaction> supplier(FraudRules rules) {
        return new FixedKeyProcessorSupplier<>() {
            @Override
            public FixedKeyProcessor<String, Transaction, ScoredTransaction> get() {
                return new FraudDetectionProcessor(rules);
            }

            @Override
            public Set<StoreBuilder<?>> stores() {
                return Set.of(Stores.keyValueStoreBuilder(
                        Stores.persistentKeyValueStore(STORE_NAME),
                        Serdes.String(),
                        new JsonSerde<>(CardHistory.class)));
            }
        };
    }

    @Override
    public void init(FixedKeyProcessorContext<String, ScoredTransaction> context) {
        this.context = context;
        this.store = context.getStateStore(STORE_NAME);
    }

    @Override
    public void process(FixedKeyRecord<String, Transaction> record) {
        String cardId = record.key();
        Transaction txn = record.value();
        if (cardId == null || txn == null) {
            log.warn("Skipping record with null key or value");
            return;
        }

        long now = txn.timestamp();
        long retentionMs = rules.retention().toMillis();

        // Load this card's history and drop anything too old to matter.
        CardHistory history = store.get(cardId);
        List<CardHistory.Entry> recent = new ArrayList<>();
        if (history != null) {
            for (CardHistory.Entry entry : history.entries()) {
                if (now - entry.timestamp() <= retentionMs) {
                    recent.add(entry);
                }
            }
        }

        List<FraudReason> reasons = new ArrayList<>();
        List<String> details = new ArrayList<>();
        checkHighAmount(txn, reasons, details);
        checkVelocity(now, recent, reasons, details);
        checkImpossibleTravel(txn, now, recent, reasons, details);

        recent.add(new CardHistory.Entry(now, txn.city()));
        store.put(cardId, new CardHistory(recent));

        context.forward(record.withValue(new ScoredTransaction(txn, reasons, details)));
    }

    private void checkHighAmount(Transaction txn, List<FraudReason> reasons, List<String> details) {
        if (txn.amount() != null && txn.amount().compareTo(rules.highAmountThreshold()) > 0) {
            reasons.add(FraudReason.HIGH_AMOUNT);
            details.add("Amount %s %s is above the limit of %s"
                    .formatted(txn.amount(), txn.currency(), rules.highAmountThreshold()));
        }
    }

    private void checkVelocity(long now, List<CardHistory.Entry> recent,
                               List<FraudReason> reasons, List<String> details) {
        long windowMs = rules.velocityWindow().toMillis();
        long inWindow = 1 + recent.stream()
                .filter(e -> Math.abs(now - e.timestamp()) <= windowMs)
                .count();
        if (inWindow > rules.velocityMaxCount()) {
            reasons.add(FraudReason.VELOCITY);
            details.add("%d transactions within %d seconds (limit %d)"
                    .formatted(inWindow, rules.velocityWindow().toSeconds(), rules.velocityMaxCount()));
        }
    }

    private void checkImpossibleTravel(Transaction txn, long now, List<CardHistory.Entry> recent,
                                       List<FraudReason> reasons, List<String> details) {
        long windowMs = rules.travelWindow().toMillis();
        recent.stream()
                .filter(e -> Math.abs(now - e.timestamp()) <= windowMs)
                .filter(e -> e.city() != null && !e.city().equalsIgnoreCase(txn.city()))
                .reduce((first, second) -> second) // the most recent other-city transaction
                .ifPresent(e -> {
                    reasons.add(FraudReason.IMPOSSIBLE_TRAVEL);
                    details.add("Used in %s and %s within %d seconds"
                            .formatted(e.city(), txn.city(), Math.abs(now - e.timestamp()) / 1000));
                });
    }
}
