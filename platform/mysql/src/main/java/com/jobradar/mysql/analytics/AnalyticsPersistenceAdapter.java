package com.jobradar.mysql.analytics;

import com.jobradar.analytics.AnalyticsRepository;
import com.jobradar.analytics.CareerLevelCount;
import com.jobradar.analytics.CompanyTrendPoint;
import com.jobradar.analytics.RegionCount;
import com.jobradar.analytics.SkillCount;
import com.jobradar.outbox.EventEnvelope;
import com.jobradar.posting.JobPosting;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AnalyticsPersistenceAdapter implements AnalyticsRepository {

    private final JdbcTemplate jdbcTemplate;

    public AnalyticsPersistenceAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean project(
            EventEnvelope event, JobPosting posting, Set<String> skills, Instant projectedAt) {
        recordLifecycleEvent(event, posting);
        int inserted = jdbcTemplate.update(
                """
                INSERT IGNORE INTO analytics_posting_state (
                    job_posting_id, company_id, location, career_min, career_max,
                    status, posting_version, published_at, projected_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                posting.id(),
                posting.companyId(),
                posting.location(),
                posting.careerMin(),
                posting.careerMax(),
                posting.status().name(),
                posting.postingVersion(),
                timestamp(posting.publishedAt()),
                Timestamp.from(projectedAt));
        boolean changed = inserted == 1;
        if (!changed) {
            Long currentVersion = jdbcTemplate.queryForObject(
                    """
                    SELECT posting_version
                    FROM analytics_posting_state
                    WHERE job_posting_id = ?
                    FOR UPDATE
                    """,
                    Long.class,
                    posting.id());
            if (currentVersion != null && posting.postingVersion() > currentVersion) {
                jdbcTemplate.update(
                        """
                        UPDATE analytics_posting_state
                        SET company_id = ?, location = ?, career_min = ?, career_max = ?,
                            status = ?, posting_version = ?, published_at = ?, projected_at = ?
                        WHERE job_posting_id = ? AND posting_version < ?
                        """,
                        posting.companyId(),
                        posting.location(),
                        posting.careerMin(),
                        posting.careerMax(),
                        posting.status().name(),
                        posting.postingVersion(),
                        timestamp(posting.publishedAt()),
                        Timestamp.from(projectedAt),
                        posting.id(),
                        posting.postingVersion());
                changed = true;
            }
        }
        if (changed) {
            replaceSkills(posting.id(), skills);
        }
        return changed;
    }

    @Override
    public void refreshDailySkillStats(LocalDate date, Instant computedAt) {
        jdbcTemplate.update("DELETE FROM daily_skill_stats WHERE stat_date = ?", Date.valueOf(date));
        jdbcTemplate.update(
                """
                INSERT INTO daily_skill_stats (
                    stat_date, skill_id, open_posting_count, computed_at
                )
                SELECT ?, ps.skill_id, COUNT(*), ?
                FROM posting_skills ps
                JOIN analytics_posting_state state
                  ON state.job_posting_id = ps.job_posting_id
                WHERE state.status = 'OPEN'
                GROUP BY ps.skill_id
                """,
                Date.valueOf(date),
                Timestamp.from(computedAt));
    }

    @Override
    public List<SkillCount> topSkills(int limit) {
        return jdbcTemplate.query(
                """
                SELECT skill.canonical_name, COUNT(*) AS posting_count
                FROM posting_skills ps
                JOIN skills skill ON skill.id = ps.skill_id
                JOIN analytics_posting_state state
                  ON state.job_posting_id = ps.job_posting_id
                WHERE state.status = 'OPEN'
                GROUP BY skill.id, skill.canonical_name
                ORDER BY posting_count DESC, skill.canonical_name ASC
                LIMIT ?
                """,
                (resultSet, rowNumber) -> new SkillCount(
                        resultSet.getString("canonical_name"),
                        resultSet.getLong("posting_count")),
                limit);
    }

    @Override
    public List<CareerLevelCount> careerLevels() {
        return jdbcTemplate.query(
                """
                SELECT career_level, COUNT(*) AS posting_count
                FROM (
                    SELECT CASE
                        WHEN career_min IS NULL AND career_max IS NULL THEN 'UNKNOWN'
                        WHEN COALESCE(career_max, 2147483647) <= 2 THEN 'ENTRY'
                        WHEN COALESCE(career_min, 0) >= 8 THEN 'SENIOR'
                        WHEN COALESCE(career_min, 0) >= 3
                             AND COALESCE(career_max, 7) <= 7 THEN 'MID'
                        ELSE 'MIXED'
                    END AS career_level
                    FROM analytics_posting_state
                    WHERE status = 'OPEN'
                ) levels
                GROUP BY career_level
                ORDER BY posting_count DESC, career_level ASC
                """,
                (resultSet, rowNumber) -> new CareerLevelCount(
                        resultSet.getString("career_level"),
                        resultSet.getLong("posting_count")));
    }

    @Override
    public List<CompanyTrendPoint> companyTrend(long companyId, Instant from) {
        return jdbcTemplate.query(
                """
                SELECT DATE(occurred_at) AS event_date,
                       SUM(event_type = 'posting.created.v1') AS created_count,
                       SUM(event_type = 'posting.closed.v1') AS closed_count,
                       SUM(event_type = 'posting.reopened.v1') AS reopened_count
                FROM analytics_posting_events
                WHERE company_id = ? AND occurred_at >= ?
                GROUP BY DATE(occurred_at)
                ORDER BY event_date ASC
                """,
                (resultSet, rowNumber) -> new CompanyTrendPoint(
                        resultSet.getDate("event_date").toLocalDate(),
                        resultSet.getLong("created_count"),
                        resultSet.getLong("closed_count"),
                        resultSet.getLong("reopened_count")),
                companyId,
                Timestamp.from(from));
    }

    @Override
    public List<RegionCount> regions(int limit) {
        return jdbcTemplate.query(
                """
                SELECT COALESCE(NULLIF(TRIM(location), ''), 'UNKNOWN') AS region,
                       COUNT(*) AS posting_count
                FROM analytics_posting_state
                WHERE status = 'OPEN'
                GROUP BY COALESCE(NULLIF(TRIM(location), ''), 'UNKNOWN')
                ORDER BY posting_count DESC, region ASC
                LIMIT ?
                """,
                (resultSet, rowNumber) -> new RegionCount(
                        resultSet.getString("region"),
                        resultSet.getLong("posting_count")),
                limit);
    }

    private void recordLifecycleEvent(EventEnvelope event, JobPosting posting) {
        if ("posting.updated.v1".equals(event.eventType())) {
            return;
        }
        jdbcTemplate.update(
                """
                INSERT IGNORE INTO analytics_posting_events (
                    source_event_id, job_posting_id, company_id, event_type,
                    posting_version, occurred_at
                ) VALUES (?, ?, ?, ?, ?, ?)
                """,
                event.eventId().toString(),
                posting.id(),
                posting.companyId(),
                event.eventType(),
                event.aggregateVersion(),
                Timestamp.from(event.occurredAt()));
    }

    private void replaceSkills(long postingId, Set<String> skills) {
        jdbcTemplate.update("DELETE FROM posting_skills WHERE job_posting_id = ?", postingId);
        for (String skill : skills) {
            jdbcTemplate.update(
                    "INSERT IGNORE INTO skills (canonical_name) VALUES (?)", skill);
            Long skillId = jdbcTemplate.queryForObject(
                    "SELECT id FROM skills WHERE canonical_name = ?", Long.class, skill);
            jdbcTemplate.update(
                    "INSERT INTO posting_skills (job_posting_id, skill_id) VALUES (?, ?)",
                    postingId,
                    skillId);
        }
    }

    private static Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }
}
