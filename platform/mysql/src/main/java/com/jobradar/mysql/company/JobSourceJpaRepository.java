package com.jobradar.mysql.company;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JobSourceJpaRepository extends JpaRepository<JobSourceEntity, Long> {

    List<JobSourceEntity> findByEnabledTrueAndNextCrawlAtLessThanEqualOrderByNextCrawlAtAsc(
            Instant now, Pageable pageable);

    @Query(value = "SELECT * FROM job_sources WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<JobSourceEntity> lockById(@Param("id") long id);

    @Query(
            value = """
                    SELECT *
                    FROM job_sources
                    WHERE enabled = TRUE
                      AND next_crawl_at <= :now
                      AND (lease_until IS NULL OR lease_until < :now)
                    ORDER BY next_crawl_at, id
                    LIMIT 1
                    FOR UPDATE SKIP LOCKED
                    """,
            nativeQuery = true)
    Optional<JobSourceEntity> lockNextDue(@Param("now") Instant now);
}
