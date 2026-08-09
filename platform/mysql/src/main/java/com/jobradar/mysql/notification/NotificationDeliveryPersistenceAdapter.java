package com.jobradar.mysql.notification;

import com.jobradar.notification.NotificationDelivery;
import com.jobradar.notification.NotificationDeliveryRepository;
import com.jobradar.mysql.UtcDateTimes;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
                    UtcDateTimes.set(statement, 4, delivery.createdAt());
                    UtcDateTimes.set(statement, 5, delivery.updatedAt());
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
    public List<NotificationDelivery> claimDue(
            Instant now, int limit, Duration leaseDuration, UUID claimToken) {
        if (limit < 1 || leaseDuration.isNegative() || leaseDuration.isZero()) {
            throw new IllegalArgumentException("Retry claim parameters are invalid");
        }
        int claimed = jdbcTemplate.update(
                """
                UPDATE notification_deliveries
                SET claim_token = ?, claim_until = ?, version = version + 1
                WHERE id IN (
                    SELECT id FROM (
                        SELECT id
                        FROM notification_deliveries
                        WHERE (status = 'PENDING'
                               OR (status = 'RETRY_WAIT' AND next_retry_at <= ?))
                          AND (claim_until IS NULL OR claim_until <= ?)
                        ORDER BY next_retry_at, id
                        LIMIT ?
                    ) AS due
                )
                """,
                claimToken.toString(),
                UtcDateTimes.toDatabase(now.plus(leaseDuration)),
                UtcDateTimes.toDatabase(now),
                UtcDateTimes.toDatabase(now),
                limit);
        if (claimed == 0) {
            return List.of();
        }
        List<Long> ids = jdbcTemplate.queryForList(
                """
                SELECT id FROM notification_deliveries
                WHERE claim_token = ?
                ORDER BY next_retry_at, id
                """,
                Long.class,
                claimToken.toString());
        return repository.findAllById(ids).stream()
                .map(NotificationDeliveryEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<NotificationDelivery> claimForAttempt(
            long deliveryId, Instant now, Duration leaseDuration, UUID claimToken) {
        int claimed = jdbcTemplate.update(
                """
                UPDATE notification_deliveries
                SET claim_token = ?, claim_until = ?, version = version + 1
                WHERE id = ?
                  AND (status = 'PENDING'
                       OR (status = 'RETRY_WAIT' AND next_retry_at <= ?))
                  AND (claim_until IS NULL OR claim_until <= ?)
                """,
                claimToken.toString(),
                UtcDateTimes.toDatabase(now.plus(leaseDuration)),
                deliveryId,
                UtcDateTimes.toDatabase(now),
                UtcDateTimes.toDatabase(now));
        return claimed == 1
                ? repository.findById(deliveryId).map(NotificationDeliveryEntity::toDomain)
                : Optional.empty();
    }

    @Override
    public List<Long> findAlertIdsByDeliveryId(long deliveryId) {
        return jdbcTemplate.queryForList(
                """
                SELECT user_job_alert_id
                FROM notification_delivery_items
                WHERE notification_delivery_id = ?
                ORDER BY id
                """,
                Long.class,
                deliveryId);
    }

    @Override
    public void updateDigestBatchStatus(
            long deliveryId, com.jobradar.notification.NotificationDeliveryStatus status) {
        jdbcTemplate.update(
                """
                UPDATE notification_digest_batches
                SET status = ?
                WHERE notification_delivery_id = ?
                """,
                status.name(),
                deliveryId);
    }
}
