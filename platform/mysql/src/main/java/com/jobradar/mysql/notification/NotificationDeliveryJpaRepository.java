package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationDeliveryStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationDeliveryJpaRepository
        extends JpaRepository<NotificationDeliveryEntity, Long> {

    List<NotificationDeliveryEntity> findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAt(
            NotificationDeliveryStatus status, Instant now, org.springframework.data.domain.Pageable pageable);
}
