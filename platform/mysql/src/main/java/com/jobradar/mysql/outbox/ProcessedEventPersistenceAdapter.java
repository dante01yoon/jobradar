package com.jobradar.mysql.outbox;

import com.jobradar.outbox.ProcessedEventRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ProcessedEventPersistenceAdapter implements ProcessedEventRepository {

    private final EntityManager entityManager;

    public ProcessedEventPersistenceAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public boolean recordIfAbsent(String consumerName, UUID eventId, Instant processedAt) {
        if (consumerName == null || consumerName.isBlank()) {
            throw new IllegalArgumentException("Consumer name must not be blank");
        }
        int inserted = entityManager
                .createNativeQuery("""
                        INSERT IGNORE INTO processed_events (consumer_name, event_id, processed_at)
                        VALUES (:consumerName, :eventId, :processedAt)
                        """)
                .setParameter("consumerName", consumerName)
                .setParameter("eventId", eventId.toString())
                .setParameter("processedAt", processedAt)
                .executeUpdate();
        return inserted == 1;
    }
}
