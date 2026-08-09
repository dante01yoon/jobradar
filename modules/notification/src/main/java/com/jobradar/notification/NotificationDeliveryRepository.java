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

    List<NotificationDelivery> claimDue(
            Instant now, int limit, Duration leaseDuration, UUID claimToken);

    Optional<NotificationDelivery> claimForAttempt(
            long deliveryId, Instant now, Duration leaseDuration, UUID claimToken);

    List<Long> findAlertIdsByDeliveryId(long deliveryId);

    void updateDigestBatchStatus(long deliveryId, NotificationDeliveryStatus status);
}
