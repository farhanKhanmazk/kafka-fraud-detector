package com.frauddetection.streams;

import com.frauddetection.common.Topics;
import com.frauddetection.common.model.FraudAlert;
import com.frauddetection.common.model.Transaction;
import com.frauddetection.common.serde.JsonSerde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.Topology;
import org.apache.kafka.streams.kstream.Branched;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Named;
import org.apache.kafka.streams.kstream.Produced;

/**
 * The stream-processing pipeline:
 *
 * <pre>
 * transactions ──► fraud rules (stateful) ──┬─► flagged ──► fraud-alerts
 *                                           └─► clean   ──► approved-transactions
 * </pre>
 */
public final class FraudDetectionTopology {

    private FraudDetectionTopology() {
    }

    public static Topology build(FraudRules rules) {
        JsonSerde<Transaction> transactionSerde = new JsonSerde<>(Transaction.class);
        JsonSerde<FraudAlert> alertSerde = new JsonSerde<>(FraudAlert.class);

        StreamsBuilder builder = new StreamsBuilder();

        KStream<String, ScoredTransaction> scored = builder
                .stream(Topics.TRANSACTIONS, Consumed.with(Serdes.String(), transactionSerde))
                .processValues(FraudDetectionProcessor.supplier(rules), Named.as("fraud-rules"));

        scored.split(Named.as("route-"))
                .branch((cardId, result) -> result.flagged(),
                        Branched.withConsumer(flagged -> flagged
                                .mapValues(result -> new FraudAlert(
                                        result.transaction(),
                                        result.reasons(),
                                        result.details(),
                                        System.currentTimeMillis()))
                                .to(Topics.FRAUD_ALERTS, Produced.with(Serdes.String(), alertSerde)),
                                "flagged"))
                .defaultBranch(
                        Branched.withConsumer(clean -> clean
                                .mapValues(ScoredTransaction::transaction)
                                .to(Topics.APPROVED_TRANSACTIONS, Produced.with(Serdes.String(), transactionSerde)),
                                "approved"));

        return builder.build();
    }
}
