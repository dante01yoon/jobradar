package com.jobradar.outbox;

public enum OutboxStatus {
    PENDING,
    CLAIMED,
    PUBLISHED,
    RETRY_WAIT
}
