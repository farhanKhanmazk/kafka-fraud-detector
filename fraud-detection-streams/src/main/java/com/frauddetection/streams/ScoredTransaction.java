package com.frauddetection.streams;

import com.frauddetection.common.model.FraudReason;
import com.frauddetection.common.model.Transaction;

import java.util.List;

/** A transaction plus the result of running every fraud rule on it. */
public record ScoredTransaction(Transaction transaction, List<FraudReason> reasons, List<String> details) {

    public boolean flagged() {
        return !reasons.isEmpty();
    }
}
