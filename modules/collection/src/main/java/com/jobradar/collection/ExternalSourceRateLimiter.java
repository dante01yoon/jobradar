package com.jobradar.collection;

import java.time.Duration;

@FunctionalInterface
public interface ExternalSourceRateLimiter {

    boolean tryAcquire(String sourceKey, int capacity, Duration refillPeriod);
}
