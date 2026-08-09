package com.jobradar.mysql.outbox;

import com.jobradar.outbox.OutboxStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface OutboxEventJpaRepository extends JpaRepository<OutboxEventEntity, Long> {

    Optional<OutboxEventEntity> findByEventId(String eventId);

    long countByStatusIn(java.util.Collection<OutboxStatus> statuses);
}
