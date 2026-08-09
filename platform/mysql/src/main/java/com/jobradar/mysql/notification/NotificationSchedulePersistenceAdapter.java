package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationSchedule;
import com.jobradar.notification.NotificationScheduleRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationSchedulePersistenceAdapter
        implements NotificationScheduleRepository {

    private final NotificationScheduleJpaRepository repository;

    public NotificationSchedulePersistenceAdapter(NotificationScheduleJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public NotificationSchedule save(NotificationSchedule schedule) {
        return repository.saveAndFlush(NotificationScheduleEntity.from(schedule)).toDomain();
    }

    @Override
    public Optional<NotificationSchedule> findByUserId(long userId) {
        return repository.findByUserId(userId).map(NotificationScheduleEntity::toDomain);
    }
}
