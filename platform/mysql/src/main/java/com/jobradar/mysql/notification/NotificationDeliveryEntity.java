package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationDelivery;
import com.jobradar.notification.NotificationDeliveryStatus;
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
@Table(name = "notification_deliveries")
class NotificationDeliveryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "user_job_alert_id", nullable = false)
    private long userJobAlertId;

    @Column(name = "channel_id", nullable = false)
    private long channelId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationDeliveryStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "claim_token", length = 36)
    private String claimToken;

    @Column(name = "claim_until")
    private Instant claimUntil;

    @Column(name = "provider_message_id", length = 500)
    private String providerMessageId;

    @Column(name = "last_error_code", length = 100)
    private String lastErrorCode;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected NotificationDeliveryEntity() {}

    static NotificationDeliveryEntity from(NotificationDelivery delivery) {
        NotificationDeliveryEntity entity = new NotificationDeliveryEntity();
        entity.id = delivery.id();
        entity.userId = delivery.userId();
        entity.userJobAlertId = delivery.userJobAlertId();
        entity.channelId = delivery.channelId();
        entity.status = delivery.status();
        entity.attemptCount = delivery.attemptCount();
        entity.nextRetryAt = delivery.nextRetryAt();
        entity.claimToken = delivery.claimToken() == null ? null : delivery.claimToken().toString();
        entity.claimUntil = delivery.claimUntil();
        entity.providerMessageId = delivery.providerMessageId();
        entity.lastErrorCode = delivery.lastErrorCode();
        entity.sentAt = delivery.sentAt();
        entity.createdAt = delivery.createdAt();
        entity.updatedAt = delivery.updatedAt();
        entity.version = delivery.version();
        return entity;
    }

    NotificationDelivery toDomain() {
        return new NotificationDelivery(
                id,
                userId,
                userJobAlertId,
                channelId,
                status,
                attemptCount,
                nextRetryAt,
                claimToken == null ? null : java.util.UUID.fromString(claimToken),
                claimUntil,
                providerMessageId,
                lastErrorCode,
                sentAt,
                createdAt,
                updatedAt,
                version);
    }
}
