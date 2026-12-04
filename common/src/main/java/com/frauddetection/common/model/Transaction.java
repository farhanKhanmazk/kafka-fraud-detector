package com.frauddetection.common.model;

import java.math.BigDecimal;

/**
 * A single card payment.
 *
 * @param timestamp event time in epoch milliseconds
 */
public record Transaction(
        String transactionId,
        String userId,
        String cardId,
        BigDecimal amount,
        String currency,
        String city,
        String merchant,
        long timestamp) {
}
