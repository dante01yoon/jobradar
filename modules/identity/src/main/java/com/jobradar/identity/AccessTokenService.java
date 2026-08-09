package com.jobradar.identity;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "jobradar.identity.enabled", havingValue = "true")
public class AccessTokenService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final SecretKeySpec signingKey;
    private final Duration lifetime;

    public AccessTokenService(
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${jobradar.identity.jwt-secret}") String encodedSecret,
            @Value("${jobradar.identity.access-token-lifetime:PT15M}") Duration lifetime) {
        this.objectMapper = objectMapper;
        this.clock = clock;
        byte[] secret;
        try {
            secret = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("JWT secret must be Base64", exception);
        }
        if (secret.length < 32) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 bytes");
        }
        this.signingKey = new SecretKeySpec(secret, "HmacSHA256");
        if (lifetime.isNegative() || lifetime.isZero()) {
            throw new IllegalArgumentException("Access token lifetime must be positive");
        }
        this.lifetime = lifetime;
    }

    public IssuedAccessToken issue(UserAccount user) {
        if (!user.canLogin()) {
            throw new IllegalStateException("Access token requires an active user");
        }
        Instant now = clock.instant();
        Instant expiresAt = now.plus(lifetime);
        String header = encodeJson(Map.of("alg", "HS256", "typ", "JWT"));
        String payload = encodeJson(Map.of(
                "iss", "jobradar",
                "sub", Long.toString(user.id()),
                "role", user.role().name(),
                "jti", UUID.randomUUID().toString(),
                "iat", now.getEpochSecond(),
                "exp", expiresAt.getEpochSecond()));
        String signingInput = header + "." + payload;
        String signature = ENCODER.encodeToString(sign(signingInput));
        return new IssuedAccessToken(new SecretValue(signingInput + "." + signature), expiresAt);
    }

    public AccessTokenClaims verify(String token) {
        String[] parts = token == null ? new String[0] : token.split("\\.", -1);
        if (parts.length != 3) {
            throw new InvalidAccessTokenException();
        }
        String signingInput = parts[0] + "." + parts[1];
        byte[] supplied;
        try {
            supplied = DECODER.decode(parts[2]);
        } catch (IllegalArgumentException exception) {
            throw new InvalidAccessTokenException();
        }
        if (!MessageDigest.isEqual(sign(signingInput), supplied)) {
            throw new InvalidAccessTokenException();
        }
        Map<String, Object> header = decodeJson(parts[0]);
        Map<String, Object> claims = decodeJson(parts[1]);
        if (!"HS256".equals(header.get("alg")) || !"jobradar".equals(claims.get("iss"))) {
            throw new InvalidAccessTokenException();
        }
        try {
            Instant issuedAt = Instant.ofEpochSecond(number(claims, "iat"));
            Instant expiresAt = Instant.ofEpochSecond(number(claims, "exp"));
            if (!expiresAt.isAfter(clock.instant())) {
                throw new InvalidAccessTokenException();
            }
            return new AccessTokenClaims(
                    Long.parseLong(claims.get("sub").toString()),
                    UserRole.valueOf(claims.get("role").toString()),
                    UUID.fromString(claims.get("jti").toString()),
                    issuedAt,
                    expiresAt);
        } catch (RuntimeException exception) {
            if (exception instanceof InvalidAccessTokenException invalid) {
                throw invalid;
            }
            throw new InvalidAccessTokenException();
        }
    }

    private String encodeJson(Map<String, Object> value) {
        try {
            return ENCODER.encodeToString(
                    objectMapper.writeValueAsBytes(value));
        } catch (JacksonException exception) {
            throw new IllegalStateException("JWT JSON serialization failed", exception);
        }
    }

    private Map<String, Object> decodeJson(String value) {
        try {
            return objectMapper.readValue(DECODER.decode(value), MAP_TYPE);
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new InvalidAccessTokenException();
        }
    }

    private byte[] sign(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(signingKey);
            return mac.doFinal(input.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    private static long number(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        throw new InvalidAccessTokenException();
    }

    public static final class InvalidAccessTokenException extends RuntimeException {
        public InvalidAccessTokenException() {
            super("Access token is invalid or expired");
        }
    }
}
