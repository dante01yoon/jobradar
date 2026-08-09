package com.jobradar.mysql.notification;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationScheduleJpaRepository
        extends JpaRepository<NotificationScheduleEntity, Long> {

    Optional<NotificationScheduleEntity> findByUserId(long userId);
}
