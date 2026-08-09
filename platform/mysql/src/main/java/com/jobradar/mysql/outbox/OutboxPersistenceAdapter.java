package com.jobradar.mysql.outbox;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxMessage;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.outbox.OutboxStatus;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Repository
public class OutboxPersistenceAdapter implements OutboxRepository {

    private final OutboxEventJpaRepository repository;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;

    public OutboxPersistenceAdapter(
            OutboxEventJpaRepository repository, EntityManager entityManager, ObjectMapper objectMapper) {
        this.repository = repository;
        this.entityManager = entityManager;
        this.objectMapper = objectMapper;
    }

    @Override
    public OutboxMessage append(EventEnvelope event, Instant availableAt) {
        return repository
                .saveAndFlush(OutboxEventEntity.pending(event, availableAt, objectMapper))
                .toDomain(objectMapper);
    }

    @Override
    public Optional<OutboxMessage> findByEventId(UUID eventId) {
        return repository.findByEventId(eventId.toString()).map(entity -> entity.toDomain(objectMapper));
    }

    @Override
    @Transactional
    public List<OutboxMessage> claimAvailable(
            Instant now, int limit, String claimant, Duration leaseDuration) {
        if (limit < 1) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        @SuppressWarnings("unchecked")
        List<Number> ids = entityManager
                .createNativeQuery("""
                        SELECT id
                        FROM outbox_events
                        WHERE (
                            (status IN ('PENDING', 'RETRY_WAIT') AND available_at <= :now)
                            OR (status = 'CLAIMED' AND claim_until <= :now)
                        )
                        ORDER BY id
                        LIMIT :limit
                        FOR UPDATE SKIP LOCKED
                        """)
                .setParameter("now", now)
                .setParameter("limit", limit)
                .getResultList();

        return ids.stream()
                .map(Number::longValue)
                .map(id -> repository.findById(id).orElseThrow())
                .map(entity -> {
                    OutboxMessage claimed = entity.toDomain(objectMapper).claim(claimant, now, leaseDuration);
                    entity.apply(claimed);
                    return claimed;
                })
                .toList();
    }

    @Override
    @Transactional
    public void markPublished(long outboxId, String claimant, Instant publishedAt) {
        OutboxEventEntity entity = repository.findById(outboxId).orElseThrow();
        entity.apply(entity.toDomain(objectMapper).markPublished(claimant, publishedAt));
    }

    @Override
    @Transactional
    public void scheduleRetry(
            long outboxId, String claimant, Instant now, Duration backoff, String error) {
        OutboxEventEntity entity = repository.findById(outboxId).orElseThrow();
        entity.apply(entity.toDomain(objectMapper).scheduleRetry(claimant, now, backoff, error));
    }

    @Override
    public long countPending() {
        return repository.countByStatusIn(List.of(OutboxStatus.PENDING, OutboxStatus.RETRY_WAIT));
    }
}
