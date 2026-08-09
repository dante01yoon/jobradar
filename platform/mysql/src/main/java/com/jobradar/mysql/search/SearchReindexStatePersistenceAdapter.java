package com.jobradar.mysql.search;

import com.jobradar.mysql.UtcDateTimes;
import com.jobradar.search.SearchReindexStateRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class SearchReindexStatePersistenceAdapter implements SearchReindexStateRepository {

    private final JdbcTemplate jdbcTemplate;

    public SearchReindexStatePersistenceAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<String> activeTarget() {
        return jdbcTemplate.query(
                        """
                        SELECT target_index FROM search_reindex_state
                        WHERE id = 1 AND status = 'ACTIVE'
                        """,
                        (resultSet, rowNumber) -> resultSet.getString(1))
                .stream()
                .findFirst();
    }

    @Override
    @Transactional
    public String beginOrResume(String proposedTarget, Instant now) {
        String currentStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM search_reindex_state WHERE id = 1 FOR UPDATE", String.class);
        if ("ACTIVE".equals(currentStatus)) {
            return jdbcTemplate.queryForObject(
                    "SELECT target_index FROM search_reindex_state WHERE id = 1", String.class);
        }
        jdbcTemplate.update(
                """
                UPDATE search_reindex_state
                SET status = 'ACTIVE', target_index = ?, started_at = ?,
                    completed_at = NULL, version = version + 1
                WHERE id = 1
                """,
                proposedTarget,
                UtcDateTimes.toDatabase(now));
        return proposedTarget;
    }

    @Override
    public void complete(String target, Instant now) {
        int updated = jdbcTemplate.update(
                """
                UPDATE search_reindex_state
                SET status = 'IDLE', target_index = NULL, completed_at = ?,
                    version = version + 1
                WHERE id = 1 AND status = 'ACTIVE' AND target_index = ?
                """,
                UtcDateTimes.toDatabase(now),
                target);
        if (updated != 1) {
            throw new IllegalStateException("Search reindex target changed before completion");
        }
    }
}
