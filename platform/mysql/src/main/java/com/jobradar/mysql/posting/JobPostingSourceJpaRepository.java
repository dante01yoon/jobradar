package com.jobradar.mysql.posting;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JobPostingSourceJpaRepository extends JpaRepository<JobPostingSourceEntity, Long> {

    Optional<JobPostingSourceEntity> findByJobSourceIdAndSourceItemKey(
            long jobSourceId, String sourceItemKey);

    Optional<JobPostingSourceEntity> findByJobSourceIdAndExternalPostingId(
            long jobSourceId, String externalPostingId);

    List<JobPostingSourceEntity> findByJobPostingIdOrderById(long jobPostingId);

    @Query(
            value = """
                    SELECT source.*
                    FROM job_posting_sources source
                    JOIN job_postings posting ON posting.id = source.job_posting_id
                    WHERE posting.company_id = :companyId
                      AND source.identity_fingerprint = :identityFingerprint
                    ORDER BY source.id
                    LIMIT 1
                    """,
            nativeQuery = true)
    Optional<JobPostingSourceEntity> findFirstByCompanyAndIdentity(
            @Param("companyId") long companyId,
            @Param("identityFingerprint") String identityFingerprint);

    @Query(
            value = """
                    SELECT *
                    FROM job_posting_sources
                    WHERE job_source_id = :jobSourceId
                      AND last_seen_generation < :generation
                      AND status <> 'CLOSED'
                    ORDER BY id
                    """,
            nativeQuery = true)
    List<JobPostingSourceEntity> findMissingCandidates(
            @Param("jobSourceId") long jobSourceId,
            @Param("generation") long generation);
}
