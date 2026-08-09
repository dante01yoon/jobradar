package com.jobradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.cache.CacheStore;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class ApiQueryCacheTest {

    @Test
    void reusesValidJsonAndReplacesCorruptCacheValues() {
        MemoryCacheStore store = new MemoryCacheStore();
        ApiQueryCache cache = new ApiQueryCache(store, JsonMapper.builder().build());
        AtomicInteger loads = new AtomicInteger();

        List<String> first = cache.getOrLoad(
                "analytics:test",
                Duration.ofMinutes(1),
                new TypeReference<>() {},
                () -> {
                    loads.incrementAndGet();
                    return List.of("Java");
                });
        List<String> second = cache.getOrLoad(
                "analytics:test",
                Duration.ofMinutes(1),
                new TypeReference<>() {},
                () -> {
                    loads.incrementAndGet();
                    return List.of("should-not-load");
                });
        store.value = "not-json";
        List<String> recovered = cache.getOrLoad(
                "analytics:test",
                Duration.ofMinutes(1),
                new TypeReference<>() {},
                () -> {
                    loads.incrementAndGet();
                    return List.of("Kafka");
                });

        assertThat(first).containsExactly("Java");
        assertThat(second).containsExactly("Java");
        assertThat(recovered).containsExactly("Kafka");
        assertThat(loads).hasValue(2);
    }

    private static final class MemoryCacheStore implements CacheStore {
        private String value;

        @Override
        public Optional<String> get(String key) {
            return Optional.ofNullable(value);
        }

        @Override
        public void put(String key, String value, Duration ttl) {
            this.value = value;
        }
    }
}
