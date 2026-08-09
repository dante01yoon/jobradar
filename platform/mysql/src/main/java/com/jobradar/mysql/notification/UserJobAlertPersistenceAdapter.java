package com.jobradar.mysql.notification;

import com.jobradar.notification.UserJobAlert;
import com.jobradar.notification.UserJobAlertRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class UserJobAlertPersistenceAdapter implements UserJobAlertRepository {

    private final UserJobAlertJpaRepository repository;
    private final EntityManager entityManager;

    public UserJobAlertPersistenceAdapter(
            UserJobAlertJpaRepository repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<UserJobAlert> createIfAbsent(UserJobAlert alert) {
        int inserted = entityManager
                .createNativeQuery("""
                        INSERT IGNORE INTO user_job_alerts (
                            user_id, job_posting_id, source_event_id, event_type,
                            posting_version, title_snapshot, posting_status,
                            read_at, created_at, version
                        ) VALUES (
                            :userId, :jobPostingId, :sourceEventId, :eventType,
                            :postingVersion, :title, :postingStatus,
                            NULL, :createdAt, 0
                        )
                        """)
                .setParameter("userId", alert.userId())
                .setParameter("jobPostingId", alert.jobPostingId())
                .setParameter("sourceEventId", alert.sourceEventId().toString())
                .setParameter("eventType", alert.eventType())
                .setParameter("postingVersion", alert.postingVersion())
                .setParameter("title", alert.title())
                .setParameter("postingStatus", alert.postingStatus())
                .setParameter("createdAt", alert.createdAt())
                .executeUpdate();
        if (inserted == 0) {
            return Optional.empty();
        }
        return repository
                .findByUserIdAndSourceEventId(alert.userId(), alert.sourceEventId().toString())
                .map(UserJobAlertEntity::toDomain);
    }

    @Override
    public UserJobAlert save(UserJobAlert alert) {
        return repository.saveAndFlush(UserJobAlertEntity.from(alert)).toDomain();
    }

    @Override
    public Optional<UserJobAlert> findById(long id) {
        return repository.findById(id).map(UserJobAlertEntity::toDomain);
    }

    @Override
    public Optional<UserJobAlert> findByIdAndUserId(long id, long userId) {
        return repository.findByIdAndUserId(id, userId).map(UserJobAlertEntity::toDomain);
    }

    @Override
    public List<UserJobAlert> findByUserId(long userId) {
        return repository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(UserJobAlertEntity::toDomain)
                .toList();
    }

    @Override
    public List<UserJobAlert> findByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        var byId = repository.findAllById(ids).stream()
                .map(UserJobAlertEntity::toDomain)
                .collect(java.util.stream.Collectors.toMap(UserJobAlert::id, alert -> alert));
        return ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
    }

    @Override
    public int markAllRead(long userId, Instant now) {
        return entityManager
                .createNativeQuery("""
                        UPDATE user_job_alerts
                        SET read_at = :now, version = version + 1
                        WHERE user_id = :userId AND read_at IS NULL
                        """)
                .setParameter("now", now)
                .setParameter("userId", userId)
                .executeUpdate();
    }
}
