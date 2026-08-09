package com.jobradar.mysql.posting;

import com.jobradar.posting.JobPostingSource;
import com.jobradar.posting.JobPostingSourceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "job_posting_sources")
class JobPostingSourceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_posting_id", nullable = false)
    private long jobPostingId;

    @Column(name = "job_source_id", nullable = false)
    private long jobSourceId;

    @Column(name = "external_posting_id", length = 255)
    private String externalPostingId;

    @Column(name = "source_item_key", nullable = false, length = 255)
    private String sourceItemKey;

    @Column(name = "canonical_url", nullable = false, length = 2000)
    private String canonicalUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private JobPostingSourceStatus status;

    @Column(name = "identity_fingerprint", nullable = false, length = 64)
    private String identityFingerprint;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "last_seen_generation", nullable = false)
    private long lastSeenGeneration;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Version
    private long version;

    protected JobPostingSourceEntity() {}

    static JobPostingSourceEntity from(JobPostingSource source) {
        JobPostingSourceEntity entity = new JobPostingSourceEntity();
        entity.id = source.id();
        entity.jobPostingId = source.jobPostingId();
        entity.jobSourceId = source.jobSourceId();
        entity.externalPostingId = source.externalPostingId();
        entity.sourceItemKey = source.sourceItemKey();
        entity.canonicalUrl = source.canonicalUrl();
        entity.status = source.status();
        entity.identityFingerprint = source.identityFingerprint();
        entity.contentHash = source.contentHash();
        entity.lastSeenGeneration = source.lastSeenGeneration();
        entity.firstSeenAt = source.firstSeenAt();
        entity.lastSeenAt = source.lastSeenAt();
        entity.version = source.version();
        return entity;
    }

    JobPostingSource toDomain() {
        return new JobPostingSource(
                id,
                jobPostingId,
                jobSourceId,
                externalPostingId,
                sourceItemKey,
                canonicalUrl,
                status,
                identityFingerprint,
                contentHash,
                lastSeenGeneration,
                firstSeenAt,
                lastSeenAt,
                version);
    }
}
