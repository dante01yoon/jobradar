package com.jobradar.api;

import com.jobradar.cache.CacheStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class ApiQueryCache {

    private static final String PREFIX = "jobradar:v1:";
    private final CacheStore cache;
    private final ObjectMapper objectMapper;

    public ApiQueryCache(CacheStore cache, ObjectMapper objectMapper) {
        this.cache = cache;
        this.objectMapper = objectMapper;
    }

    public <T> T getOrLoad(
            String key, Duration ttl, TypeReference<T> type, Supplier<T> loader) {
        String versionedKey = PREFIX + key;
        var cached = cache.get(versionedKey);
        if (cached.isPresent()) {
            try {
                return objectMapper.readValue(cached.get(), type);
            } catch (JacksonException ignored) {
                // A stale or incompatible value is replaced from the source of truth below.
            }
        }
        T loaded = loader.get();
        try {
            cache.put(versionedKey, objectMapper.writeValueAsString(loaded), ttl);
        } catch (JacksonException ignored) {
            // Serialization failure must not turn a successful source query into an API failure.
        }
        return loaded;
    }

    public static String hashedKey(String namespace, String value) {
        if (namespace == null || !namespace.matches("[a-z0-9:-]{1,100}")) {
            throw new IllegalArgumentException("Cache namespace is invalid");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return namespace + ":" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
