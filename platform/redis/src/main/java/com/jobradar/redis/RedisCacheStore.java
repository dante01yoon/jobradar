package com.jobradar.redis;

import com.jobradar.cache.CacheStore;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisCacheStore implements CacheStore {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheStore.class);
    private final StringRedisTemplate redis;

    public RedisCacheStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Optional<String> get(String key) {
        requireKey(key);
        try {
            return Optional.ofNullable(redis.opsForValue().get(key));
        } catch (DataAccessException exception) {
            log.warn("Redis read cache unavailable; continuing with source of truth");
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, String value, Duration ttl) {
        requireKey(key);
        if (value == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("Cache value and positive TTL are required");
        }
        try {
            redis.opsForValue().set(key, value, ttl);
        } catch (DataAccessException exception) {
            log.warn("Redis read cache unavailable; result was not cached");
        }
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > 512) {
            throw new IllegalArgumentException("Cache key is invalid");
        }
    }
}
