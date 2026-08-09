package com.jobradar.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationDeliveryRepository {

    Optional<NotificationDelivery> createIfAbsent(NotificationDelivery delivery);

    NotificationDelivery save(NotificationDelivery delivery);

    Optional<NotificationDelivery> findById(long id);

    List<NotificationDelivery> findRetryable(Instant now, int limit);
}
