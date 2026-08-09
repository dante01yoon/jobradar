package com.jobradar.mysql.posting;

import com.jobradar.posting.CrawlObservationRepository;
import com.jobradar.posting.PostingSnapshotRepository;
import com.jobradar.mysql.UtcDateTimes;
import java.time.Instant;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Repository
public class PostingHistoryJdbcAdapter
        implements CrawlObservationRepository, PostingSnapshotRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public PostingHistoryJdbcAdapter(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean recordIfAbsent(
            long crawlRunId,
            long jobSourceId,
            long jobPostingSourceId,
            String sourceItemKey,
            long stagingId,
            Instant observedAt) {
        return jdbcTemplate.update(
                        """
                        INSERT IGNORE INTO crawl_observations (
                            crawl_run_id, job_source_id, job_posting_source_id,
                            source_item_key, staging_id, observed_at
                        ) VALUES (?, ?, ?, ?, ?, ?)
                        """,
                        crawlRunId,
                        jobSourceId,
                        jobPostingSourceId,
                        sourceItemKey,
                        stagingId,
                        UtcDateTimes.toDatabase(observedAt))
                == 1;
    }

    @Override
    public boolean saveIfAbsent(
            long jobPostingId,
            long postingVersion,
            String contentHash,
            Map<String, Object> snapshot,
            Instant createdAt) {
        return jdbcTemplate.update(
                        """
                        INSERT IGNORE INTO job_posting_snapshots (
                            job_posting_id, posting_version, content_hash,
                            snapshot_payload, created_at
                        ) VALUES (?, ?, ?, ?, ?)
                        """,
                        jobPostingId,
                        postingVersion,
                        contentHash,
                        writeJson(snapshot),
                        UtcDateTimes.toDatabase(createdAt))
                == 1;
    }

    private String writeJson(Map<String, Object> snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Posting snapshot is not serializable", exception);
        }
    }
}
