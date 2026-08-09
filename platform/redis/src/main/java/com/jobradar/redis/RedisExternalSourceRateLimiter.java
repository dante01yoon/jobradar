package com.jobradar.redis;

import com.jobradar.collection.ExternalSourceRateLimiter;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class RedisExternalSourceRateLimiter implements ExternalSourceRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisExternalSourceRateLimiter.class);
    private static final String KEY_PREFIX = "jobradar:v1:rate-limit:external:";
    private static final DefaultRedisScript<Long> TOKEN_BUCKET = new DefaultRedisScript<>("""
            local capacity = tonumber(ARGV[1])
            local refill_ms = tonumber(ARGV[2])
            local clock = redis.call('TIME')
            local now_ms = (tonumber(clock[1]) * 1000) + math.floor(tonumber(clock[2]) / 1000)
            local state = redis.call('HMGET', KEYS[1], 'tokens', 'refilled_at')
            local tokens = tonumber(state[1]) or capacity
            local refilled_at = tonumber(state[2]) or now_ms
            if now_ms < refilled_at then
              refilled_at = now_ms
            end
            tokens = math.min(capacity, tokens + ((now_ms - refilled_at) * capacity / refill_ms))
            local permitted = 0
            if tokens >= 1 then
              tokens = tokens - 1
              permitted = 1
            end
            redis.call('HSET', KEYS[1], 'tokens', tokens, 'refilled_at', now_ms)
            redis.call('PEXPIRE', KEYS[1], (refill_ms * 2) + 1000)
            return permitted
            """, Long.class);

    private final StringRedisTemplate redis;

    public RedisExternalSourceRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean tryAcquire(String sourceKey, int capacity, Duration refillPeriod) {
        requirePolicy(sourceKey, capacity, refillPeriod);
        try {
            Long result = redis.execute(
                    TOKEN_BUCKET,
                    List.of(KEY_PREFIX + sourceKey),
                    Integer.toString(capacity),
                    Long.toString(refillPeriod.toMillis()));
            return Long.valueOf(1L).equals(result);
        } catch (DataAccessException exception) {
            log.warn("Redis source rate limiter unavailable; external call denied");
            return false;
        }
    }

    private static void requirePolicy(String sourceKey, int capacity, Duration refillPeriod) {
        if (sourceKey == null
                || sourceKey.isBlank()
                || sourceKey.length() > 240
                || !sourceKey.matches("[a-zA-Z0-9:_-]+")) {
            throw new IllegalArgumentException("Source rate limit key is invalid");
        }
        if (capacity <= 0 || capacity > 1_000) {
            throw new IllegalArgumentException("Source rate limit capacity is invalid");
        }
        if (refillPeriod == null
                || refillPeriod.isZero()
                || refillPeriod.isNegative()
                || refillPeriod.compareTo(Duration.ofDays(1)) > 0) {
            throw new IllegalArgumentException("Source rate limit refill period is invalid");
        }
    }
}
