package com.frauddetection.streams;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Thresholds for every fraud rule.
 *
 * @param highAmountThreshold a single transaction above this amount is flagged
 * @param velocityMaxCount    more than this many transactions on one card inside
 *                            {@code velocityWindow} is flagged
 * @param velocityWindow      time window for the velocity rule
 * @param travelWindow        two transactions in different cities inside this window are flagged
 */
public record FraudRules(
        BigDecimal highAmountThreshold,
        int velocityMaxCount,
        Duration velocityWindow,
        Duration travelWindow) {

    public static FraudRules defaults() {
        return new FraudRules(
                new BigDecimal("100000"),
                5,
                Duration.ofMinutes(1),
                Duration.ofMinutes(10));
    }

    /** How long a card's history must be kept to evaluate every rule. */
    public Duration retention() {
        return velocityWindow.compareTo(travelWindow) >= 0 ? velocityWindow : travelWindow;
    }
}
