package com.jobradar.mysql.collection;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectedPostingStagingRepository;
import com.jobradar.collection.StagedPosting;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
public class StagingJdbcAdapter implements CollectedPostingStagingRepository {

    private static final TypeReference<Map<String, Object>> RAW_PAYLOAD_TYPE = new TypeReference<>() {};

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;
    private final ObjectMapper objectMapper;

    public StagingJdbcAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbcTemplate,
            ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void saveBatch(long crawlRunId, List<CollectedPosting> postings, Instant createdAt) {
        if (postings.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(
                """
                INSERT INTO collected_posting_staging (
                    crawl_run_id, source_item_key, external_posting_id, source_url, apply_url,
                    title, description, location_text, career_text, employment_type,
                    published_at, expires_at, raw_payload, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE source_item_key = VALUES(source_item_key)
                """,
                postings,
                500,
                (statement, posting) -> bind(statement, crawlRunId, posting, createdAt));
    }

    @Override
    public List<StagedPosting> findUnprocessedPage(long crawlRunId, long afterId, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        return jdbcTemplate.query(
                """
                SELECT *
                FROM collected_posting_staging
                WHERE crawl_run_id = ? AND id > ? AND processed_at IS NULL
                ORDER BY id
                LIMIT ?
                """,
                (resultSet, rowNumber) -> new StagedPosting(
                        resultSet.getLong("id"),
                        resultSet.getLong("crawl_run_id"),
                        new CollectedPosting(
                                resultSet.getString("source_item_key"),
                                resultSet.getString("external_posting_id"),
                                resultSet.getString("source_url"),
                                resultSet.getString("apply_url"),
                                resultSet.getString("title"),
                                resultSet.getString("description"),
                                resultSet.getString("location_text"),
                                resultSet.getString("career_text"),
                                resultSet.getString("employment_type"),
                                toInstant(resultSet.getTimestamp("published_at")),
                                toInstant(resultSet.getTimestamp("expires_at")),
                                readJson(resultSet.getString("raw_payload"))),
                        toInstant(resultSet.getTimestamp("processed_at")),
                        resultSet.getTimestamp("created_at").toInstant()),
                crawlRunId,
                afterId,
                limit);
    }

    @Override
    public void markProcessed(List<Long> stagingIds, Instant processedAt) {
        if (stagingIds.isEmpty()) {
            return;
        }
        namedJdbcTemplate.update(
                "UPDATE collected_posting_staging SET processed_at = :processedAt WHERE id IN (:ids)",
                new MapSqlParameterSource()
                        .addValue("processedAt", Timestamp.from(processedAt))
                        .addValue("ids", stagingIds));
    }

    @Override
    public long countByCrawlRunId(long crawlRunId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM collected_posting_staging WHERE crawl_run_id = ?",
                Long.class,
                crawlRunId);
        return count == null ? 0 : count;
    }

    private void bind(
            PreparedStatement statement,
            long crawlRunId,
            CollectedPosting posting,
            Instant createdAt)
            throws SQLException {
        statement.setLong(1, crawlRunId);
        statement.setString(2, posting.sourceItemKey());
        statement.setString(3, posting.externalPostingId());
        statement.setString(4, posting.sourceUrl());
        statement.setString(5, posting.applyUrl());
        statement.setString(6, posting.title());
        statement.setString(7, posting.description());
        statement.setString(8, posting.location());
        statement.setString(9, posting.career());
        statement.setString(10, posting.employmentType());
        setInstant(statement, 11, posting.publishedAt());
        setInstant(statement, 12, posting.expiresAt());
        statement.setString(13, writeJson(posting.rawPayload()));
        statement.setTimestamp(14, Timestamp.from(createdAt));
    }

    private static void setInstant(PreparedStatement statement, int index, Instant value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(index, Timestamp.from(value));
        }
    }

    private String writeJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Staging payload is not serializable", exception);
        }
    }

    private Map<String, Object> readJson(String value) {
        if (value == null) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(value, RAW_PAYLOAD_TYPE);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored staging payload is invalid", exception);
        }
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
