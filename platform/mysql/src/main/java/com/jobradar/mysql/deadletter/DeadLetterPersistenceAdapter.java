package com.jobradar.mysql.deadletter;

import com.jobradar.deadletter.DeadLetterEvent;
import com.jobradar.deadletter.DeadLetterRepository;
import com.jobradar.deadletter.DeadLetterStatus;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class DeadLetterPersistenceAdapter implements DeadLetterRepository {

    private final JdbcTemplate jdbcTemplate;

    public DeadLetterPersistenceAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public DeadLetterEvent recordIfAbsent(DeadLetterEvent event) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        int inserted = jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement(
                            """
                            INSERT IGNORE INTO dead_letter_events (
                                original_topic, original_partition, original_offset,
                                consumer_group, event_id, message_key, payload,
                                exception_class, failure_message, retry_count,
                                status, created_at, version
                            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, 0)
                            """,
                            Statement.RETURN_GENERATED_KEYS);
                    statement.setString(1, event.originalTopic());
                    statement.setInt(2, event.originalPartition());
                    statement.setLong(3, event.originalOffset());
                    statement.setString(4, event.consumerGroup());
                    statement.setString(
                            5, event.eventId() == null ? null : event.eventId().toString());
                    statement.setString(6, event.messageKey());
                    statement.setString(7, event.payload());
                    statement.setString(8, event.exceptionClass());
                    statement.setString(9, event.failureMessage());
                    statement.setInt(10, event.retryCount());
                    statement.setTimestamp(11, Timestamp.from(event.createdAt()));
                    return statement;
                },
                keys);
        if (inserted == 1 && keys.getKey() != null) {
            return findById(keys.getKey().longValue()).orElseThrow();
        }
        return jdbcTemplate.query(
                        """
                        SELECT * FROM dead_letter_events
                        WHERE consumer_group = ? AND original_topic = ?
                          AND original_partition = ? AND original_offset = ?
                        """,
                        this::map,
                        event.consumerGroup(),
                        event.originalTopic(),
                        event.originalPartition(),
                        event.originalOffset())
                .stream()
                .findFirst()
                .orElseThrow();
    }

    @Override
    public List<DeadLetterEvent> findAll(int limit) {
        return jdbcTemplate.query(
                """
                SELECT * FROM dead_letter_events
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """,
                this::map,
                limit);
    }

    @Override
    @Transactional
    public Optional<DeadLetterEvent> claimForReplay(
            long id, Instant now, Duration leaseDuration) {
        int claimed = jdbcTemplate.update(
                """
                UPDATE dead_letter_events
                SET status = 'REPLAYING', replay_claim_until = ?, version = version + 1
                WHERE id = ?
                  AND (status = 'PENDING'
                       OR (status = 'REPLAYING' AND replay_claim_until <= ?))
                """,
                Timestamp.from(now.plus(leaseDuration)),
                id,
                Timestamp.from(now));
        return claimed == 1 ? findById(id) : Optional.empty();
    }

    @Override
    public void markReplayed(long id, Instant replayedAt) {
        int updated = jdbcTemplate.update(
                """
                UPDATE dead_letter_events
                SET status = 'REPLAYED', replayed_at = ?, replay_claim_until = NULL,
                    version = version + 1
                WHERE id = ? AND status = 'REPLAYING'
                """,
                Timestamp.from(replayedAt),
                id);
        if (updated != 1) {
            throw new IllegalStateException("Dead-letter replay claim was lost: " + id);
        }
    }

    @Override
    public void releaseReplay(long id) {
        jdbcTemplate.update(
                """
                UPDATE dead_letter_events
                SET status = 'PENDING', replay_claim_until = NULL, version = version + 1
                WHERE id = ? AND status = 'REPLAYING'
                """,
                id);
    }

    private Optional<DeadLetterEvent> findById(long id) {
        return jdbcTemplate.query(
                        "SELECT * FROM dead_letter_events WHERE id = ?", this::map, id)
                .stream()
                .findFirst();
    }

    private DeadLetterEvent map(ResultSet resultSet, int rowNumber) throws SQLException {
        String eventId = resultSet.getString("event_id");
        return new DeadLetterEvent(
                resultSet.getLong("id"),
                resultSet.getString("original_topic"),
                resultSet.getInt("original_partition"),
                resultSet.getLong("original_offset"),
                resultSet.getString("consumer_group"),
                eventId == null ? null : UUID.fromString(eventId),
                resultSet.getString("message_key"),
                resultSet.getString("payload"),
                resultSet.getString("exception_class"),
                resultSet.getString("failure_message"),
                resultSet.getInt("retry_count"),
                DeadLetterStatus.valueOf(resultSet.getString("status")),
                instant(resultSet, "replay_claim_until"),
                resultSet.getTimestamp("created_at").toInstant(),
                instant(resultSet, "replayed_at"),
                resultSet.getLong("version"));
    }

    private static Instant instant(ResultSet resultSet, String column) throws SQLException {
        Timestamp value = resultSet.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
