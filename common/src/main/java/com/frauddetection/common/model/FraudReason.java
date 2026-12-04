package com.frauddetection.common.model;

/** Why a transaction was flagged. */
public enum FraudReason {
    /** A single transaction above the configured amount limit. */
    HIGH_AMOUNT,
    /** Too many transactions on one card in a short window. */
    VELOCITY,
    /** The same card used in two different cities too close together in time. */
    IMPOSSIBLE_TRAVEL
}
