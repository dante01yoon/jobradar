package com.jobradar.mysql.notification;

import com.jobradar.notification.UserJobAlert;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_job_alerts")
class UserJobAlertEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "job_posting_id", nullable = false)
    private long jobPostingId;

    @Column(name = "source_event_id", nullable = false, length = 36)
    private String sourceEventId;

    @Column(name = "event_type", nullable = false, length = 150)
    private String eventType;

    @Column(name = "posting_version", nullable = false)
    private long postingVersion;

    @Column(name = "title_snapshot", nullable = false, length = 500)
    private String title;

    @Column(name = "posting_status", nullable = false, length = 30)
    private String postingStatus;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected UserJobAlertEntity() {}

    static UserJobAlertEntity from(UserJobAlert alert) {
        UserJobAlertEntity entity = new UserJobAlertEntity();
        entity.id = alert.id();
        entity.userId = alert.userId();
        entity.jobPostingId = alert.jobPostingId();
        entity.sourceEventId = alert.sourceEventId().toString();
        entity.eventType = alert.eventType();
        entity.postingVersion = alert.postingVersion();
        entity.title = alert.title();
        entity.postingStatus = alert.postingStatus();
        entity.readAt = alert.readAt();
        entity.createdAt = alert.createdAt();
        entity.version = alert.version();
        return entity;
    }

    UserJobAlert toDomain() {
        return new UserJobAlert(
                id,
                userId,
                jobPostingId,
                UUID.fromString(sourceEventId),
                eventType,
                postingVersion,
                title,
                postingStatus,
                readAt,
                createdAt,
                version);
    }
}
