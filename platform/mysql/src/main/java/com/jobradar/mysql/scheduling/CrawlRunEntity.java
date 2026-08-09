package com.jobradar.mysql.scheduling;

import com.jobradar.scheduling.CrawlResult;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunStatus;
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
import java.util.UUID;

@Entity
@Table(name = "crawl_runs")
class CrawlRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_source_id", nullable = false)
    private long jobSourceId;

    @Column(nullable = false)
    private long generation;

    @Column(name = "correlation_id", nullable = false, length = 36)
    private String correlationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CrawlRunStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private CrawlResult result;

    @Column(name = "item_count", nullable = false)
    private int itemCount;

    @Column(name = "adapter_version", length = 100)
    private String adapterVersion;

    @Column(name = "processing_cursor", nullable = false)
    private long processingCursor;

    @Column(name = "processing_owner", length = 100)
    private String processingOwner;

    @Column(name = "processing_lease_until")
    private Instant processingLeaseUntil;

    @Column(name = "error_code", length = 100)
    private String errorCode;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "collection_started_at")
    private Instant collectionStartedAt;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected CrawlRunEntity() {}

    private CrawlRunEntity(CrawlRun run) {
        this.id = run.id();
        this.jobSourceId = run.jobSourceId();
        this.generation = run.generation();
        this.correlationId = run.correlationId().toString();
        this.status = run.status();
        this.result = run.result();
        this.itemCount = run.itemCount();
        this.adapterVersion = run.adapterVersion();
        this.processingCursor = run.processingCursor();
        this.processingOwner = run.processingOwner();
        this.processingLeaseUntil = run.processingLeaseUntil();
        this.errorCode = run.errorCode();
        this.errorMessage = run.errorMessage();
        this.requestedAt = run.requestedAt();
        this.collectionStartedAt = run.collectionStartedAt();
        this.collectedAt = run.collectedAt();
        this.processedAt = run.processedAt();
        this.updatedAt = run.updatedAt();
        this.version = run.version();
    }

    static CrawlRunEntity from(CrawlRun run) {
        return new CrawlRunEntity(run);
    }

    CrawlRun toDomain() {
        return new CrawlRun(
                id,
                jobSourceId,
                generation,
                UUID.fromString(correlationId),
                status,
                result,
                itemCount,
                adapterVersion,
                processingCursor,
                processingOwner,
                processingLeaseUntil,
                errorCode,
                errorMessage,
                requestedAt,
                collectionStartedAt,
                collectedAt,
                processedAt,
                updatedAt,
                version);
    }
}
