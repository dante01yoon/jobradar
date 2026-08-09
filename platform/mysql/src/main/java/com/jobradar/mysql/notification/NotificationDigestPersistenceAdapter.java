package com.jobradar.mysql.notification;

import com.jobradar.mysql.UtcDateTimes;
import com.jobradar.notification.NotificationCadence;
import com.jobradar.notification.NotificationDelivery;
import com.jobradar.notification.NotificationDeliveryRepository;
import com.jobradar.notification.NotificationDigestRepository;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationDigestPersistenceAdapter implements NotificationDigestRepository {

    private final JdbcTemplate jdbcTemplate;
    private final NotificationDeliveryRepository deliveries;

    public NotificationDigestPersistenceAdapter(
            JdbcTemplate jdbcTemplate, NotificationDeliveryRepository deliveries) {
        this.jdbcTemplate = jdbcTemplate;
        this.deliveries = deliveries;
    }

    @Override
    public List<NotificationDelivery> createDue(
            Instant now, int limit, int maximumItemsPerDigest) {
        List<NotificationDelivery> prepared = new ArrayList<>();
        int remaining = limit;
        for (NotificationCadence cadence : List.of(
                NotificationCadence.HOURLY, NotificationCadence.DAILY)) {
            if (remaining == 0) {
                break;
            }
            DigestWindow window = window(cadence, now);
            for (Candidate candidate : candidates(cadence, window.end(), remaining)) {
                NotificationDelivery delivery = createBatch(
                        candidate, cadence, window, now, maximumItemsPerDigest);
                if (delivery != null) {
                    prepared.add(delivery);
                    remaining--;
                }
            }
        }
        return List.copyOf(prepared);
    }

    private List<Candidate> candidates(
            NotificationCadence cadence, Instant cutoff, int limit) {
        return jdbcTemplate.query(
                """
                SELECT schedule.user_id, channel.id AS channel_id
                FROM notification_schedules schedule
                JOIN notification_channels channel
                  ON channel.user_id = schedule.user_id AND channel.status = 'ACTIVE'
                WHERE schedule.cadence = ?
                  AND EXISTS (
                      SELECT 1
                      FROM user_job_alerts alert
                      WHERE alert.user_id = schedule.user_id
                        AND alert.created_at < ?
                        AND NOT EXISTS (
                            SELECT 1 FROM notification_delivery_items item
                            WHERE item.user_job_alert_id = alert.id
                              AND item.channel_id = channel.id
                        )
                  )
                ORDER BY schedule.user_id, channel.id
                LIMIT ?
                """,
                (resultSet, rowNumber) -> new Candidate(
                        resultSet.getLong("user_id"), resultSet.getLong("channel_id")),
                cadence.name(),
                UtcDateTimes.toDatabase(cutoff),
                limit);
    }

    private NotificationDelivery createBatch(
            Candidate candidate,
            NotificationCadence cadence,
            DigestWindow window,
            Instant now,
            int maximumItems) {
        int inserted = jdbcTemplate.update(
                """
                INSERT IGNORE INTO notification_digest_batches (
                    user_id, channel_id, cadence, window_start, window_end,
                    status, scheduled_at, created_at
                ) VALUES (?, ?, ?, ?, ?, 'PREPARING', ?, ?)
                """,
                candidate.userId(),
                candidate.channelId(),
                cadence.name(),
                UtcDateTimes.toDatabase(window.start()),
                UtcDateTimes.toDatabase(window.end()),
                UtcDateTimes.toDatabase(now),
                UtcDateTimes.toDatabase(now));
        if (inserted == 0) {
            return null;
        }
        Long batchId = jdbcTemplate.queryForObject(
                """
                SELECT id FROM notification_digest_batches
                WHERE user_id = ? AND channel_id = ? AND cadence = ? AND window_start = ?
                """,
                Long.class,
                candidate.userId(),
                candidate.channelId(),
                cadence.name(),
                UtcDateTimes.toDatabase(window.start()));
        List<Long> alertIds = jdbcTemplate.queryForList(
                """
                SELECT alert.id
                FROM user_job_alerts alert
                WHERE alert.user_id = ? AND alert.created_at < ?
                  AND NOT EXISTS (
                      SELECT 1 FROM notification_delivery_items item
                      WHERE item.user_job_alert_id = alert.id AND item.channel_id = ?
                  )
                ORDER BY alert.created_at, alert.id
                LIMIT ?
                """,
                Long.class,
                candidate.userId(),
                UtcDateTimes.toDatabase(window.end()),
                candidate.channelId(),
                maximumItems);
        if (alertIds.isEmpty()) {
            jdbcTemplate.update("DELETE FROM notification_digest_batches WHERE id = ?", batchId);
            return null;
        }
        long deliveryId = insertDelivery(
                candidate.userId(), alertIds.getFirst(), candidate.channelId(), now);
        for (long alertId : alertIds) {
            jdbcTemplate.update(
                    """
                    INSERT INTO notification_delivery_items (
                        notification_delivery_id, user_job_alert_id, channel_id
                    ) VALUES (?, ?, ?)
                    """,
                    deliveryId,
                    alertId,
                    candidate.channelId());
        }
        jdbcTemplate.update(
                """
                UPDATE notification_digest_batches
                SET status = 'PREPARED', notification_delivery_id = ?
                WHERE id = ?
                """,
                deliveryId,
                batchId);
        return deliveries.findById(deliveryId).orElseThrow();
    }

    private long insertDelivery(long userId, long alertId, long channelId, Instant now) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement(
                            """
                            INSERT INTO notification_deliveries (
                                user_id, user_job_alert_id, channel_id, status, attempt_count,
                                created_at, updated_at, version
                            ) VALUES (?, ?, ?, 'PENDING', 0, ?, ?, 0)
                            """,
                            Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, userId);
                    statement.setLong(2, alertId);
                    statement.setLong(3, channelId);
                    UtcDateTimes.set(statement, 4, now);
                    UtcDateTimes.set(statement, 5, now);
                    return statement;
                },
                keys);
        if (keys.getKey() == null) {
            throw new IllegalStateException("Digest delivery id was not generated");
        }
        return keys.getKey().longValue();
    }

    private static DigestWindow window(NotificationCadence cadence, Instant now) {
        if (cadence == NotificationCadence.HOURLY) {
            Instant end = now.truncatedTo(ChronoUnit.HOURS);
            return new DigestWindow(end.minus(Duration.ofHours(1)), end);
        }
        Instant end = LocalDate.ofInstant(now, ZoneOffset.UTC)
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);
        return new DigestWindow(end.minus(Duration.ofDays(1)), end);
    }

    private record Candidate(long userId, long channelId) {}

    private record DigestWindow(Instant start, Instant end) {}
}
