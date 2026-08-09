package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationChannel;
import com.jobradar.notification.NotificationChannelStatus;
import com.jobradar.notification.NotificationChannelType;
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
@Table(name = "notification_channels")
class NotificationChannelEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel_type", nullable = false, length = 30)
    private NotificationChannelType type;

    @Column(name = "encrypted_destination", nullable = false, columnDefinition = "text")
    private String encryptedDestination;

    @Column(name = "masked_destination", nullable = false, length = 500)
    private String maskedDestination;

    @Column(name = "key_version", nullable = false)
    private int keyVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationChannelStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected NotificationChannelEntity() {}

    static NotificationChannelEntity from(NotificationChannel channel) {
        NotificationChannelEntity entity = new NotificationChannelEntity();
        entity.id = channel.id();
        entity.userId = channel.userId();
        entity.type = channel.type();
        entity.encryptedDestination = channel.encryptedDestination();
        entity.maskedDestination = channel.maskedDestination();
        entity.keyVersion = channel.keyVersion();
        entity.status = channel.status();
        entity.createdAt = channel.createdAt();
        entity.updatedAt = channel.updatedAt();
        entity.version = channel.version();
        return entity;
    }

    NotificationChannel toDomain() {
        return new NotificationChannel(
                id,
                userId,
                type,
                encryptedDestination,
                maskedDestination,
                keyVersion,
                status,
                createdAt,
                updatedAt,
                version);
    }
}
