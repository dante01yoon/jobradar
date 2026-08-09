package com.jobradar.redis;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

@EnabledIfEnvironmentVariable(named = "LIVE_REDIS_TESTS", matches = "true")
class RedisCacheStoreLiveIntegrationTest {

    private static final GenericContainer<?> REDIS = new GenericContainer<>(
                    DockerImageName.parse("redis:8.8.1"))
            .withExposedPorts(6379);
    private static LettuceConnectionFactory connectionFactory;

    @BeforeAll
    static void startRedis() {
        REDIS.start();
        RedisStandaloneConfiguration configuration = new RedisStandaloneConfiguration(
                REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory = new LettuceConnectionFactory(configuration);
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
    }

    @AfterAll
    static void stopRedis() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
        REDIS.stop();
    }

    @Test
    void writesReadsAndExpiresVersionedKeys() throws Exception {
        StringRedisTemplate template = new StringRedisTemplate(connectionFactory);
        template.afterPropertiesSet();
        RedisCacheStore cache = new RedisCacheStore(template);

        cache.put("jobradar:v1:test", "cached", Duration.ofMillis(150));
        assertThat(cache.get("jobradar:v1:test")).contains("cached");

        Thread.sleep(250);
        assertThat(cache.get("jobradar:v1:test")).isEmpty();
    }

    @Test
    void tokenBucketAtomicallyRejectsCallsBeyondCapacity() {
        StringRedisTemplate template = new StringRedisTemplate(connectionFactory);
        template.afterPropertiesSet();
        RedisExternalSourceRateLimiter limiter = new RedisExternalSourceRateLimiter(template);
        String sourceKey = "api:ashby:" + UUID.randomUUID().toString().replace("-", "");

        assertThat(limiter.tryAcquire(sourceKey, 2, Duration.ofHours(1))).isTrue();
        assertThat(limiter.tryAcquire(sourceKey, 2, Duration.ofHours(1))).isTrue();
        assertThat(limiter.tryAcquire(sourceKey, 2, Duration.ofHours(1))).isFalse();
    }
}
