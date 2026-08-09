package com.jobradar.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IdentityStateTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");
    private static final String HASH = "a".repeat(64);

    @Test
    void userBecomesLoginEligibleOnlyAfterEmailVerification() {
        UserAccount pending = UserAccount.signup(
                        " User@Example.COM ", "$2a$test", UserRole.USER, NOW)
                .withId(1L);

        UserAccount active = pending.verifyEmail(NOW.plusSeconds(1));

        assertThat(pending.normalizedEmail()).isEqualTo("user@example.com");
        assertThat(pending.canLogin()).isFalse();
        assertThat(active.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(active.canLogin()).isTrue();
    }

    @Test
    void emailVerificationCanBeUsedOnlyWhilePendingAndBeforeExpiry() {
        EmailVerification pending = EmailVerification.pending(
                        1L, HASH, NOW, NOW.plusSeconds(300))
                .withId(2L);

        EmailVerification verified = pending.verify(NOW.plusSeconds(1));

        assertThat(verified.status()).isEqualTo(EmailVerificationStatus.VERIFIED);
        assertThatIllegalStateException()
                .isThrownBy(() -> verified.verify(NOW.plusSeconds(2)));
        assertThatIllegalStateException()
                .isThrownBy(() -> pending.verify(NOW.plusSeconds(301)));
    }

    @Test
    void rotatedRefreshTokenReuseIsAnExplicitSecurityState() {
        RefreshTokenSession active = RefreshTokenSession.active(
                        1L, UUID.randomUUID(), HASH, NOW, NOW.plusSeconds(3600))
                .withId(3L);

        RefreshTokenSession rotated = active.rotateTo(4L, NOW.plusSeconds(1));
        RefreshTokenSession reused = rotated.detectReuse(NOW.plusSeconds(2));

        assertThat(rotated.status()).isEqualTo(RefreshTokenStatus.ROTATED);
        assertThat(rotated.rotatedToId()).isEqualTo(4L);
        assertThat(reused.status()).isEqualTo(RefreshTokenStatus.REUSE_DETECTED);
        assertThat(reused.revokedAt()).isEqualTo(NOW.plusSeconds(2));
    }
}
