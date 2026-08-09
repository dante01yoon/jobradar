package com.jobradar.mysql.notification;

import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationDeliveryJpaRepository
        extends JpaRepository<NotificationDeliveryEntity, Long> {}
