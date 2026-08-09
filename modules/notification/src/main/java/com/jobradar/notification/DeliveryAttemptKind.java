package com.jobradar.notification;

public enum DeliveryAttemptKind {
    SENT,
    RETRYABLE_FAILURE,
    PERMANENT_FAILURE,
    UNKNOWN
}
