package com.jobradar.outbox;

public record RelayBatchResult(int claimed, int published, int retryScheduled) {

    public RelayBatchResult {
        if (claimed < 0 || published < 0 || retryScheduled < 0) {
            throw new IllegalArgumentException("Relay counts must not be negative");
        }
        if (published + retryScheduled != claimed) {
            throw new IllegalArgumentException("Every claimed event needs an outcome");
        }
    }
}
