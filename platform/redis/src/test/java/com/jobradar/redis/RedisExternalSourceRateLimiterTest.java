package com.jobradar.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class RedisExternalSourceRateLimiterTest {

    @Test
    @SuppressWarnings("unchecked")
    void failsClosedWhenRedisIsUnavailable() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenThrow(new RedisConnectionFailureException("redis unavailable"));
        RedisExternalSourceRateLimiter limiter = new RedisExternalSourceRateLimiter(redis);

        assertThat(limiter.tryAcquire("api:ashby:openai", 5, Duration.ofMinutes(1)))
                .isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void returnsAtomicScriptDecision() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenReturn(1L, 0L);
        RedisExternalSourceRateLimiter limiter = new RedisExternalSourceRateLimiter(redis);

        assertThat(limiter.tryAcquire("api:ashby:openai", 1, Duration.ofHours(1)))
                .isTrue();
        assertThat(limiter.tryAcquire("api:ashby:openai", 1, Duration.ofHours(1)))
                .isFalse();
    }
}
