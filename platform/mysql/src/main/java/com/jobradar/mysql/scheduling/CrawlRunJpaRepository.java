package com.jobradar.mysql.scheduling;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CrawlRunJpaRepository extends JpaRepository<CrawlRunEntity, Long> {

    Optional<CrawlRunEntity> findByJobSourceIdAndGeneration(long jobSourceId, long generation);

    @Query(value = "SELECT * FROM crawl_runs WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<CrawlRunEntity> lockById(@Param("id") long id);

    @Modifying
    @Query(
            value = """
                    UPDATE crawl_runs
                    SET status = 'COLLECTING',
                        collection_started_at = COALESCE(collection_started_at, :now),
                        updated_at = :now,
                        version = version + 1
                    WHERE id = :id
                      AND (
                        status = 'REQUESTED'
                        OR (status = 'COLLECTING' AND updated_at <= :staleBefore)
                      )
                    """,
            nativeQuery = true)
    int tryStartCollection(
            @Param("id") long id,
            @Param("now") Instant now,
            @Param("staleBefore") Instant staleBefore);

    @Modifying
    @Query(
            value = """
                    UPDATE crawl_runs
                    SET status = 'REQUESTED',
                        updated_at = :now,
                        version = version + 1
                    WHERE id = :id AND status = 'COLLECTING'
                    """,
            nativeQuery = true)
    int releaseCollectionForRetry(@Param("id") long id, @Param("now") Instant now);
}
