package com.frauddetection.streams;

import com.frauddetection.common.Topics;
import com.frauddetection.common.model.FraudAlert;
import com.frauddetection.common.model.FraudReason;
import com.frauddetection.common.model.Transaction;
import com.frauddetection.common.serde.JsonSerde;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FraudDetectionTopologyTest {

    private static final long T0 = 1_700_000_000_000L;

    private TopologyTestDriver driver;
    private TestInputTopic<String, Transaction> transactions;
    private TestOutputTopic<String, FraudAlert> alerts;
    private TestOutputTopic<String, Transaction> approved;

    @BeforeEach
    void setUp() {
        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "fraud-detection-test");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");

        driver = new TopologyTestDriver(FraudDetectionTopology.build(FraudRules.defaults()), props);
        transactions = driver.createInputTopic(Topics.TRANSACTIONS,
                new StringSerializer(), new JsonSerde<>(Transaction.class));
        alerts = driver.createOutputTopic(Topics.FRAUD_ALERTS,
                new StringDeserializer(), new JsonSerde<>(FraudAlert.class));
        approved = driver.createOutputTopic(Topics.APPROVED_TRANSACTIONS,
                new StringDeserializer(), new JsonSerde<>(Transaction.class));
    }

    @AfterEach
    void tearDown() {
        driver.close();
    }

    @Test
    void normalTransactionIsApproved() {
        send(txn("card-1", "Mumbai", "2500", T0));

        assertEquals(1, approved.getQueueSize());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void highAmountIsFlagged() {
        send(txn("card-1", "Mumbai", "250000", T0));

        FraudAlert alert = alerts.readValue();
        assertEquals(List.of(FraudReason.HIGH_AMOUNT), alert.reasons());
        assertTrue(approved.isEmpty());
    }

    @Test
    void differentCityWithinWindowIsImpossibleTravel() {
        send(txn("card-1", "Mumbai", "2000", T0));
        send(txn("card-1", "London", "9000", T0 + Duration.ofMinutes(2).toMillis()));

        assertEquals(1, approved.getQueueSize(), "first transaction is fine");
        FraudAlert alert = alerts.readValue();
        assertEquals(List.of(FraudReason.IMPOSSIBLE_TRAVEL), alert.reasons());
        assertEquals("London", alert.transaction().city());
    }

    @Test
    void differentCityOutsideWindowIsApproved() {
        send(txn("card-1", "Mumbai", "2000", T0));
        send(txn("card-1", "London", "9000", T0 + Duration.ofMinutes(11).toMillis()));

        assertEquals(2, approved.getQueueSize());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void tooManyTransactionsInOneMinuteIsVelocity() {
        for (int i = 0; i < 6; i++) {
            send(txn("card-1", "Delhi", "100", T0 + i * 5_000L));
        }

        assertEquals(5, approved.getQueueSize(), "first five are within the limit");
        assertEquals(List.of(FraudReason.VELOCITY), alerts.readValue().reasons());
    }

    @Test
    void cardsAreTrackedIndependently() {
        send(txn("card-1", "Mumbai", "2000", T0));
        send(txn("card-2", "London", "2000", T0 + 1_000));

        assertEquals(2, approved.getQueueSize());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void multipleRulesCanFireTogether() {
        send(txn("card-1", "Mumbai", "2000", T0));
        send(txn("card-1", "Dubai", "300000", T0 + 30_000));

        FraudAlert alert = alerts.readValue();
        assertEquals(List.of(FraudReason.HIGH_AMOUNT, FraudReason.IMPOSSIBLE_TRAVEL), alert.reasons());
        assertEquals(2, alert.details().size());
    }

    private void send(Transaction txn) {
        transactions.pipeInput(txn.cardId(), txn);
    }

    private static Transaction txn(String cardId, String city, String amount, long timestamp) {
        return new Transaction(UUID.randomUUID().toString(), "user-" + cardId, cardId,
                new BigDecimal(amount), "INR", city, "Amazon", timestamp);
    }
}
