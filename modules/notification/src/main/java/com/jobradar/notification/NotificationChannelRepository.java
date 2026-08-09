package com.jobradar.notification;

import java.util.List;
import java.util.Optional;

public interface NotificationChannelRepository {

    NotificationChannel save(NotificationChannel channel);

    Optional<NotificationChannel> findById(long id);

    Optional<NotificationChannel> findByIdAndUserId(long id, long userId);

    Optional<NotificationChannel> findByUserIdAndType(long userId, NotificationChannelType type);

    List<NotificationChannel> findActiveByUserId(long userId);
}
