package com.frauddetection.common;

/** Central place for topic names so every module agrees on them. */
public final class Topics {

    /** Raw payment events published by the transaction producer. Keyed by cardId. */
    public static final String TRANSACTIONS = "transactions";

    /** Transactions flagged by at least one fraud rule. Keyed by cardId. */
    public static final String FRAUD_ALERTS = "fraud-alerts";

    /** Transactions that passed every fraud rule. Keyed by cardId. */
    public static final String APPROVED_TRANSACTIONS = "approved-transactions";

    private Topics() {
    }

    /** Reads the broker address from KAFKA_BOOTSTRAP_SERVERS, defaulting to a local broker. */
    public static String bootstrapServers() {
        String value = System.getenv("KAFKA_BOOTSTRAP_SERVERS");
        return value == null || value.isBlank() ? "localhost:9092" : value;
    }
}
