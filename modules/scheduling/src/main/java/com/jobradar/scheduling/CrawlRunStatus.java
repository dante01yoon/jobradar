package com.jobradar.scheduling;

public enum CrawlRunStatus {
    REQUESTED,
    COLLECTING,
    COLLECTED_FULL,
    COLLECTED_PARTIAL,
    PROCESSING,
    PROCESSED,
    FAILED,
    STALE
}
