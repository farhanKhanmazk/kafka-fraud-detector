package com.frauddetection.streams;

import com.frauddetection.common.Topics;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.Topology;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;
import java.util.concurrent.CountDownLatch;

/** Starts the Kafka Streams fraud detection application. */
public class FraudDetectionApp {

    private static final Logger log = LoggerFactory.getLogger(FraudDetectionApp.class);

    public static void main(String[] args) {
        Properties props = new Properties();
        // All instances with the same application.id share the work, like a consumer group.
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "fraud-detection-streams");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, Topics.bootstrapServers());
        // Read, update state and write output atomically: each transaction is scored exactly once.
        props.put(StreamsConfig.PROCESSING_GUARANTEE_CONFIG, StreamsConfig.EXACTLY_ONCE_V2);
        props.put(StreamsConfig.COMMIT_INTERVAL_MS_CONFIG, 1000);

        Topology topology = FraudDetectionTopology.build(FraudRules.defaults());
        log.info("Topology:\n{}", topology.describe());

        KafkaStreams streams = new KafkaStreams(topology, props);
        CountDownLatch latch = new CountDownLatch(1);

        streams.setUncaughtExceptionHandler(error -> {
            log.error("Stream thread failed", error);
            return org.apache.kafka.streams.errors.StreamsUncaughtExceptionHandler
                    .StreamThreadExceptionResponse.SHUTDOWN_CLIENT;
        });
        streams.setStateListener((newState, oldState) -> {
            log.info("State changed {} -> {}", oldState, newState);
            if (newState == KafkaStreams.State.NOT_RUNNING || newState == KafkaStreams.State.ERROR) {
                latch.countDown();
            }
        });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            streams.close();
            latch.countDown();
        }));

        streams.start();
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        streams.close();
    }
}
