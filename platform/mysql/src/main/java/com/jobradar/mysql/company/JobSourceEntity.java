package com.jobradar.mysql.company;

import com.jobradar.company.JobSource;
import com.jobradar.company.SourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Entity
@Table(name = "job_sources")
class JobSourceEntity {

    private static final TypeReference<Map<String, Object>> CONFIGURATION_TYPE = new TypeReference<>() {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private SourceType sourceType;

    @Column(name = "external_company_key", nullable = false, length = 200)
    private String externalCompanyKey;

    @Column(nullable = false, columnDefinition = "json")
    private String configuration;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "crawl_interval_seconds", nullable = false)
    private long crawlIntervalSeconds;

    @Column(name = "next_crawl_at", nullable = false)
    private Instant nextCrawlAt;

    @Column(name = "lease_owner", length = 100)
    private String leaseOwner;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @Column(name = "last_scheduled_generation", nullable = false)
    private long lastScheduledGeneration;

    @Column(name = "last_applied_generation", nullable = false)
    private long lastAppliedGeneration;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected JobSourceEntity() {}

    private JobSourceEntity(JobSource source, ObjectMapper objectMapper) {
        this.id = source.id();
        this.companyId = source.companyId();
        this.sourceType = source.sourceType();
        this.externalCompanyKey = source.externalCompanyKey();
        this.configuration = writeConfiguration(source.configuration(), objectMapper);
        this.enabled = source.enabled();
        this.crawlIntervalSeconds = source.crawlInterval().toSeconds();
        this.nextCrawlAt = source.nextCrawlAt();
        this.leaseOwner = source.leaseOwner();
        this.leaseUntil = source.leaseUntil();
        this.lastScheduledGeneration = source.lastScheduledGeneration();
        this.lastAppliedGeneration = source.lastAppliedGeneration();
        this.consecutiveFailures = source.consecutiveFailures();
        this.createdAt = source.createdAt();
        this.updatedAt = source.updatedAt();
        this.version = source.version();
    }

    static JobSourceEntity from(JobSource source, ObjectMapper objectMapper) {
        return new JobSourceEntity(source, objectMapper);
    }

    JobSource toDomain(ObjectMapper objectMapper) {
        return new JobSource(
                id,
                companyId,
                sourceType,
                externalCompanyKey,
                readConfiguration(configuration, objectMapper),
                enabled,
                Duration.ofSeconds(crawlIntervalSeconds),
                nextCrawlAt,
                leaseOwner,
                leaseUntil,
                lastScheduledGeneration,
                lastAppliedGeneration,
                consecutiveFailures,
                createdAt,
                updatedAt,
                version);
    }

    private static String writeConfiguration(
            Map<String, Object> configuration, ObjectMapper objectMapper) {
        try {
            return objectMapper.writeValueAsString(configuration);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Job source configuration is not serializable", exception);
        }
    }

    private static Map<String, Object> readConfiguration(
            String configuration, ObjectMapper objectMapper) {
        try {
            return objectMapper.readValue(configuration, CONFIGURATION_TYPE);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored job source configuration is invalid", exception);
        }
    }
}
