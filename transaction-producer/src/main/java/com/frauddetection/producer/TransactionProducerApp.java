package com.frauddetection.producer;

import com.frauddetection.common.Topics;
import com.frauddetection.common.model.Transaction;
import com.frauddetection.common.serde.JsonSerde;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The publisher. Acts like a payment gateway and sends every card transaction to the
 * {@value Topics#TRANSACTIONS} topic.
 *
 * <p>Environment variables:
 * <ul>
 *   <li>KAFKA_BOOTSTRAP_SERVERS (default localhost:9092)</li>
 *   <li>TPS: batches per second (default 5)</li>
 *   <li>CARDS: number of simulated cards (default 50)</li>
 *   <li>FRAUD_PROBABILITY: chance a batch is a fraud scenario (default 0.05)</li>
 * </ul>
 */
public class TransactionProducerApp {

    private static final Logger log = LoggerFactory.getLogger(TransactionProducerApp.class);

    public static void main(String[] args) throws InterruptedException {
        int tps = intEnv("TPS", 5);
        int cards = intEnv("CARDS", 50);
        double fraudProbability = Double.parseDouble(envOrDefault("FRAUD_PROBABILITY", "0.05"));

        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, Topics.bootstrapServers());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.CLIENT_ID_CONFIG, "transaction-producer");
        // Never lose a payment: wait for all in-sync replicas to acknowledge.
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        // Retries cannot create duplicate messages.
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        // Small batching delay for better throughput.
        props.put(ProducerConfig.LINGER_MS_CONFIG, 5);

        TransactionGenerator generator = new TransactionGenerator(cards, fraudProbability, System.nanoTime());
        AtomicBoolean running = new AtomicBoolean(true);
        CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running.set(false);
            try {
                stopped.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));

        log.info("Publishing to '{}' at {} batches/sec across {} cards (fraud probability {})",
                Topics.TRANSACTIONS, tps, cards, fraudProbability);

        long sleepMs = Math.max(1, 1000L / tps);
        try (KafkaProducer<String, Transaction> producer =
                     new KafkaProducer<>(props, new StringSerializer(), new JsonSerde<>(Transaction.class))) {
            while (running.get()) {
                for (Transaction txn : generator.nextBatch()) {
                    // Key = cardId, so every event for a card lands on the same partition, in order.
                    ProducerRecord<String, Transaction> record =
                            new ProducerRecord<>(Topics.TRANSACTIONS, txn.cardId(), txn);
                    producer.send(record, (metadata, error) -> {
                        if (error != null) {
                            log.error("Failed to send {}", txn.transactionId(), error);
                        } else {
                            log.info("Sent {} {} {} {} -> partition {} offset {}",
                                    txn.cardId(), txn.city(), txn.amount(), txn.merchant(),
                                    metadata.partition(), metadata.offset());
                        }
                    });
                }
                Thread.sleep(sleepMs);
            }
        } finally {
            log.info("Producer stopped");
            stopped.countDown();
        }
    }

    private static int intEnv(String name, int defaultValue) {
        return Integer.parseInt(envOrDefault(name, String.valueOf(defaultValue)));
    }

    private static String envOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
