package com.frauddetection.consumer;

import com.frauddetection.common.Topics;
import com.frauddetection.common.model.FraudAlert;
import com.frauddetection.common.model.FraudReason;
import com.frauddetection.common.model.Transaction;
import com.frauddetection.common.serde.JsonSerde;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The consumer. Reads the {@value Topics#FRAUD_ALERTS} topic and acts on every alert.
 * Here it prints the alert and keeps running totals per reason; this is the place to add
 * email or Slack notifications, or to save alerts to a database.
 *
 * <p>Start several copies with the same group id and Kafka splits the topic's partitions
 * between them.
 */
public class AlertConsumerApp {

    private static final Logger log = LoggerFactory.getLogger(AlertConsumerApp.class);

    public static void main(String[] args) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, Topics.bootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "fraud-alert-notifier");
        // On first start, read alerts from the beginning of the topic.
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        // Commit offsets ourselves, only after an alert has been handled (at-least-once).
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        // Only see alerts from committed Streams transactions (pairs with exactly_once_v2).
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");

        Map<FraudReason, Long> totals = new EnumMap<>(FraudReason.class);
        KafkaConsumer<String, FraudAlert> consumer =
                new KafkaConsumer<>(props, new StringDeserializer(), new JsonSerde<>(FraudAlert.class));

        Thread mainThread = Thread.currentThread();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            consumer.wakeup(); // makes poll() throw WakeupException so the loop can exit cleanly
            try {
                mainThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));

        try (consumer) {
            consumer.subscribe(List.of(Topics.FRAUD_ALERTS));
            log.info("Listening for alerts on '{}'", Topics.FRAUD_ALERTS);
            while (true) {
                ConsumerRecords<String, FraudAlert> records = consumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, FraudAlert> record : records) {
                    handle(record.value());
                    record.value().reasons().forEach(r -> totals.merge(r, 1L, Long::sum));
                }
                if (!records.isEmpty()) {
                    consumer.commitSync();
                    log.info("Alert totals so far: {}", totals);
                }
            }
        } catch (WakeupException e) {
            log.info("Shutting down alert consumer");
        }
    }

    private static void handle(FraudAlert alert) {
        Transaction t = alert.transaction();
        StringBuilder message = new StringBuilder()
                .append("\n================ FRAUD ALERT ================\n")
                .append("Card:     ").append(t.cardId()).append(" (").append(t.userId()).append(")\n")
                .append("Amount:   ").append(t.amount()).append(' ').append(t.currency()).append('\n')
                .append("Where:    ").append(t.merchant()).append(", ").append(t.city()).append('\n')
                .append("When:     ").append(Instant.ofEpochMilli(t.timestamp())).append('\n')
                .append("Reasons:  ").append(alert.reasons()).append('\n');
        alert.details().forEach(d -> message.append("          - ").append(d).append('\n'));
        message.append("=============================================");
        log.warn(message.toString());
    }
}
