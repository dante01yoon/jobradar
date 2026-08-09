package com.jobradar.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NotificationDeliveryTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void keepsUnknownSeparateFromRetryableAndPermanentFailure() {
        NotificationDelivery pending = NotificationDelivery.pending(1L, 2L, 3L, NOW);

        NotificationDelivery retry = pending.retry(
                "HTTP_503", NOW.plusSeconds(1), Duration.ofMinutes(2));
        NotificationDelivery unknown = pending.unknown("TIMEOUT", NOW.plusSeconds(1));
        NotificationDelivery failed = pending.failed("HTTP_400", NOW.plusSeconds(1));

        assertThat(retry.status()).isEqualTo(NotificationDeliveryStatus.RETRY_WAIT);
        assertThat(retry.nextRetryAt()).isEqualTo(NOW.plusSeconds(121));
        assertThat(unknown.status()).isEqualTo(NotificationDeliveryStatus.UNKNOWN);
        assertThat(unknown.nextRetryAt()).isNull();
        assertThat(failed.status()).isEqualTo(NotificationDeliveryStatus.FAILED);
    }
}
