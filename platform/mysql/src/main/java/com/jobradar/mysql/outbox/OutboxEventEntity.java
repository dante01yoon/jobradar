package com.jobradar.mysql.outbox;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxStatus;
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
import java.util.Map;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Entity
@Table(name = "outbox_events")
class OutboxEventEntity {

    private static final TypeReference<Map<String, Object>> PAYLOAD_TYPE = new TypeReference<>() {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36, unique = true)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 150)
    private String eventType;

    @Column(name = "event_version", nullable = false)
    private int eventVersion;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "correlation_id", nullable = false, length = 36)
    private String correlationId;

    @Column(name = "aggregate_type", nullable = false, length = 100)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private long aggregateId;

    @Column(name = "aggregate_version", nullable = false)
    private long aggregateVersion;

    @Column(nullable = false, columnDefinition = "json")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OutboxStatus status;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "claimed_by", length = 100)
    private String claimedBy;

    @Column(name = "claim_until")
    private Instant claimUntil;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected OutboxEventEntity() {}

    static OutboxEventEntity pending(EventEnvelope event, Instant availableAt, ObjectMapper objectMapper) {
        OutboxEventEntity entity = new OutboxEventEntity();
        entity.eventId = event.eventId().toString();
        entity.eventType = event.eventType();
        entity.eventVersion = event.eventVersion();
        entity.occurredAt = event.occurredAt();
        entity.correlationId = event.correlationId().toString();
        entity.aggregateType = event.aggregateType();
        entity.aggregateId = event.aggregateId();
        entity.aggregateVersion = event.aggregateVersion();
        entity.payload = writePayload(event.payload(), objectMapper);
        entity.status = OutboxStatus.PENDING;
        entity.availableAt = availableAt;
        entity.attemptCount = 0;
        entity.createdAt = availableAt;
        entity.updatedAt = availableAt;
        return entity;
    }

    OutboxMessage toDomain(ObjectMapper objectMapper) {
        EventEnvelope event = new EventEnvelope(
                UUID.fromString(eventId),
                eventType,
                eventVersion,
                occurredAt,
                UUID.fromString(correlationId),
                aggregateType,
                aggregateId,
                aggregateVersion,
                readPayload(payload, objectMapper));
        return new OutboxMessage(
                id,
                event,
                status,
                availableAt,
                claimedBy,
                claimUntil,
                attemptCount,
                publishedAt,
                lastError,
                createdAt,
                updatedAt,
                version);
    }

    void apply(OutboxMessage message) {
        this.status = message.status();
        this.availableAt = message.availableAt();
        this.claimedBy = message.claimedBy();
        this.claimUntil = message.claimUntil();
        this.attemptCount = message.attemptCount();
        this.publishedAt = message.publishedAt();
        this.lastError = message.lastError();
        this.updatedAt = message.updatedAt();
    }

    private static String writePayload(Map<String, Object> payload, ObjectMapper objectMapper) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Outbox payload is not serializable", exception);
        }
    }

    private static Map<String, Object> readPayload(String payload, ObjectMapper objectMapper) {
        try {
            return objectMapper.readValue(payload, PAYLOAD_TYPE);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored Outbox payload is invalid", exception);
        }
    }
}
