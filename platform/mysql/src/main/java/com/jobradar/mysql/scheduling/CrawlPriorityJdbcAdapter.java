package com.jobradar.mysql.scheduling;

import com.jobradar.mysql.UtcDateTimes;
import com.jobradar.scheduling.CrawlPriorityRepository;
import com.jobradar.scheduling.CrawlPrioritySignals;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CrawlPriorityJdbcAdapter implements CrawlPriorityRepository {

    private static final String SIGNALS_SQL = """
            WITH recent_counts AS (
                SELECT company_id, COUNT(*) AS posting_count
                FROM job_postings
                WHERE created_at >= ?
                GROUP BY company_id
            ),
            interest_counts AS (
                SELECT company_id, COUNT(DISTINCT user_id) AS user_count
                FROM watch_subscriptions
                WHERE enabled = TRUE
                GROUP BY company_id
            )
            SELECT
                COALESCE((SELECT posting_count FROM recent_counts WHERE company_id = ?), 0),
                COALESCE((SELECT user_count FROM interest_counts WHERE company_id = ?), 0),
                COALESCE((SELECT MAX(posting_count) FROM recent_counts), 0),
                COALESCE((SELECT MAX(user_count) FROM interest_counts), 0)
            """;

    private final JdbcTemplate jdbcTemplate;

    public CrawlPriorityJdbcAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public CrawlPrioritySignals load(long companyId, Instant recentSince) {
        if (companyId <= 0 || recentSince == null) {
            throw new IllegalArgumentException("Company and recent window are required");
        }
        return jdbcTemplate.queryForObject(
                SIGNALS_SQL,
                (resultSet, rowNumber) -> new CrawlPrioritySignals(
                        resultSet.getLong(1),
                        resultSet.getLong(2),
                        resultSet.getLong(3),
                        resultSet.getLong(4)),
                UtcDateTimes.toDatabase(recentSince),
                companyId,
                companyId);
    }
}
