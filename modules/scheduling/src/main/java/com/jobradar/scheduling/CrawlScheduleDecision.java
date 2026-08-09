package com.jobradar.scheduling;

import java.time.Duration;

public record CrawlScheduleDecision(
        double score,
        CrawlPriority priority,
        Duration baseInterval,
        Duration scheduledInterval) {}
