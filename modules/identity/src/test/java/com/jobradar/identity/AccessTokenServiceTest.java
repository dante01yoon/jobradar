package com.jobradar.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AccessTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");
    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void issuesAndVerifiesSignedAccessToken() {
        AccessTokenService service = serviceAt(NOW);
        UserAccount user = activeUser();

        IssuedAccessToken issued = service.issue(user);
        AccessTokenClaims claims = service.verify(issued.token().value());

        assertThat(claims.userId()).isEqualTo(1L);
        assertThat(claims.role()).isEqualTo(UserRole.ADMIN);
        assertThat(claims.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(issued.token().toString()).isEqualTo("[REDACTED]");
    }

    @Test
    void rejectsTamperingAndExpiry() {
        IssuedAccessToken issued = serviceAt(NOW).issue(activeUser());
        String token = issued.token().value();
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("A") ? "B" : "A");

        assertThatThrownBy(() -> serviceAt(NOW).verify(tampered))
                .isInstanceOf(AccessTokenService.InvalidAccessTokenException.class);
        assertThatThrownBy(() -> serviceAt(NOW.plus(Duration.ofMinutes(16))).verify(token))
                .isInstanceOf(AccessTokenService.InvalidAccessTokenException.class);
    }

    private static AccessTokenService serviceAt(Instant now) {
        return new AccessTokenService(
                JsonMapper.builder().build(),
                Clock.fixed(now, ZoneOffset.UTC),
                SECRET,
                Duration.ofMinutes(15));
    }

    private static UserAccount activeUser() {
        return UserAccount.signup("admin@example.com", "$2a$test", UserRole.ADMIN, NOW)
                .withId(1L)
                .verifyEmail(NOW);
    }
}
