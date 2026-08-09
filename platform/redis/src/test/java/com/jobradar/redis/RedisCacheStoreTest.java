package com.jobradar.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisCacheStoreTest {

    @Test
    void readCacheFailsOpenWhenRedisIsUnavailable() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue())
                .thenThrow(new RedisConnectionFailureException("redis unavailable"));
        RedisCacheStore cache = new RedisCacheStore(redis);

        assertThat(cache.get("jobradar:v1:test")).isEmpty();
        assertThatCode(() -> cache.put(
                        "jobradar:v1:test", "value", Duration.ofMinutes(1)))
                .doesNotThrowAnyException();
    }
}
