package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationCadence;
import com.jobradar.notification.NotificationSchedule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "notification_schedules")
class NotificationScheduleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationCadence cadence;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected NotificationScheduleEntity() {}

    static NotificationScheduleEntity from(NotificationSchedule schedule) {
        NotificationScheduleEntity entity = new NotificationScheduleEntity();
        entity.id = schedule.id();
        entity.userId = schedule.userId();
        entity.cadence = schedule.cadence();
        entity.createdAt = schedule.createdAt();
        entity.updatedAt = schedule.updatedAt();
        entity.version = schedule.version();
        return entity;
    }

    NotificationSchedule toDomain() {
        return new NotificationSchedule(id, userId, cadence, createdAt, updatedAt, version);
    }
}
