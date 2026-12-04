package com.frauddetection.common.model;

import java.util.List;

/**
 * A transaction that broke one or more fraud rules.
 *
 * @param reasons    every rule that fired
 * @param details    human-readable explanation, one entry per reason
 * @param detectedAt wall-clock time of detection in epoch milliseconds
 */
public record FraudAlert(
        Transaction transaction,
        List<FraudReason> reasons,
        List<String> details,
        long detectedAt) {
}
