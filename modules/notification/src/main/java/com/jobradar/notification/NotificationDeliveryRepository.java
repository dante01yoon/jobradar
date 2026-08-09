package com.jobradar.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationDeliveryRepository {

    Optional<NotificationDelivery> createIfAbsent(NotificationDelivery delivery);

    NotificationDelivery save(NotificationDelivery delivery);

    Optional<NotificationDelivery> findById(long id);

    List<NotificationDelivery> claimRetryable(
            Instant now, int limit, Duration leaseDuration, UUID claimToken);
}
