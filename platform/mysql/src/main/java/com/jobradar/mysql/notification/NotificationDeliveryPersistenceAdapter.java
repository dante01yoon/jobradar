package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationDelivery;
import com.jobradar.notification.NotificationDeliveryRepository;
import com.jobradar.notification.NotificationDeliveryStatus;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationDeliveryPersistenceAdapter
        implements NotificationDeliveryRepository {

    private final NotificationDeliveryJpaRepository repository;
    private final JdbcTemplate jdbcTemplate;

    public NotificationDeliveryPersistenceAdapter(
            NotificationDeliveryJpaRepository repository, JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<NotificationDelivery> createIfAbsent(NotificationDelivery delivery) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        int inserted = jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement(
                            """
                            INSERT IGNORE INTO notification_deliveries (
                                user_id, user_job_alert_id, channel_id, status, attempt_count,
                                created_at, updated_at, version
                            ) VALUES (?, ?, ?, 'PENDING', 0, ?, ?, 0)
                            """,
                            Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, delivery.userId());
                    statement.setLong(2, delivery.userJobAlertId());
                    statement.setLong(3, delivery.channelId());
                    statement.setTimestamp(4, Timestamp.from(delivery.createdAt()));
                    statement.setTimestamp(5, Timestamp.from(delivery.updatedAt()));
                    return statement;
                },
                keys);
        if (inserted == 0 || keys.getKey() == null) {
            return Optional.empty();
        }
        long id = keys.getKey().longValue();
        jdbcTemplate.update(
                """
                INSERT INTO notification_delivery_items (
                    notification_delivery_id, user_job_alert_id, channel_id
                ) VALUES (?, ?, ?)
                """,
                id,
                delivery.userJobAlertId(),
                delivery.channelId());
        return repository.findById(id).map(NotificationDeliveryEntity::toDomain);
    }

    @Override
    public NotificationDelivery save(NotificationDelivery delivery) {
        return repository.saveAndFlush(NotificationDeliveryEntity.from(delivery)).toDomain();
    }

    @Override
    public Optional<NotificationDelivery> findById(long id) {
        return repository.findById(id).map(NotificationDeliveryEntity::toDomain);
    }

    @Override
    public List<NotificationDelivery> findRetryable(Instant now, int limit) {
        return repository
                .findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAt(
                        NotificationDeliveryStatus.RETRY_WAIT, now, PageRequest.of(0, limit))
                .stream()
                .map(NotificationDeliveryEntity::toDomain)
                .toList();
    }
}
