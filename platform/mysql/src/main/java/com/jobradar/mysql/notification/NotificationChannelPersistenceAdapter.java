package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationChannel;
import com.jobradar.notification.NotificationChannelRepository;
import com.jobradar.notification.NotificationChannelStatus;
import com.jobradar.notification.NotificationChannelType;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationChannelPersistenceAdapter
        implements NotificationChannelRepository {

    private final NotificationChannelJpaRepository repository;

    public NotificationChannelPersistenceAdapter(NotificationChannelJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public NotificationChannel save(NotificationChannel channel) {
        return repository.saveAndFlush(NotificationChannelEntity.from(channel)).toDomain();
    }

    @Override
    public Optional<NotificationChannel> findById(long id) {
        return repository.findById(id).map(NotificationChannelEntity::toDomain);
    }

    @Override
    public Optional<NotificationChannel> findByIdAndUserId(long id, long userId) {
        return repository.findByIdAndUserId(id, userId).map(NotificationChannelEntity::toDomain);
    }

    @Override
    public Optional<NotificationChannel> findByUserIdAndType(
            long userId, NotificationChannelType type) {
        return repository.findByUserIdAndType(userId, type).map(NotificationChannelEntity::toDomain);
    }

    @Override
    public List<NotificationChannel> findActiveByUserId(long userId) {
        return repository
                .findByUserIdAndStatusOrderById(userId, NotificationChannelStatus.ACTIVE)
                .stream()
                .map(NotificationChannelEntity::toDomain)
                .toList();
    }
}
