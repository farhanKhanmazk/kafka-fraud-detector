package com.frauddetection.streams;

import java.util.List;

/**
 * What the state store remembers about one card: its recent transactions.
 * Stored as JSON in a RocksDB-backed key-value store, keyed by cardId.
 */
public record CardHistory(List<Entry> entries) {

    /** The minimum we need from a past transaction to evaluate the rules. */
    public record Entry(long timestamp, String city) {
    }

    public static CardHistory empty() {
        return new CardHistory(List.of());
    }
}
