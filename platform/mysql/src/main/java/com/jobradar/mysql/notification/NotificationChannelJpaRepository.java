package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationChannelStatus;
import com.jobradar.notification.NotificationChannelType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationChannelJpaRepository
        extends JpaRepository<NotificationChannelEntity, Long> {

    Optional<NotificationChannelEntity> findByIdAndUserId(long id, long userId);

    Optional<NotificationChannelEntity> findByUserIdAndType(
            long userId, NotificationChannelType type);

    List<NotificationChannelEntity> findByUserIdAndStatusOrderById(
            long userId, NotificationChannelStatus status);
}
