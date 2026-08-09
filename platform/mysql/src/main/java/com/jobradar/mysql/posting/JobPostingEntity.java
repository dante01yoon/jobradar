package com.jobradar.mysql.posting;

import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingStatus;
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
@Table(name = "job_postings")
class JobPostingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private long companyId;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, columnDefinition = "mediumtext")
    private String description;

    @Column(name = "location_text", length = 500)
    private String location;

    @Column(name = "career_min")
    private Integer careerMin;

    @Column(name = "career_max")
    private Integer careerMax;

    @Column(name = "employment_type", length = 100)
    private String employmentType;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobPostingStatus status;

    @Column(name = "posting_version", nullable = false)
    private long postingVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected JobPostingEntity() {}

    static JobPostingEntity from(JobPosting posting) {
        JobPostingEntity entity = new JobPostingEntity();
        entity.id = posting.id();
        entity.companyId = posting.companyId();
        entity.title = posting.title();
        entity.description = posting.description();
        entity.location = posting.location();
        entity.careerMin = posting.careerMin();
        entity.careerMax = posting.careerMax();
        entity.employmentType = posting.employmentType();
        entity.publishedAt = posting.publishedAt();
        entity.expiresAt = posting.expiresAt();
        entity.status = posting.status();
        entity.postingVersion = posting.postingVersion();
        entity.createdAt = posting.createdAt();
        entity.updatedAt = posting.updatedAt();
        entity.version = posting.version();
        return entity;
    }

    JobPosting toDomain() {
        return new JobPosting(
                id,
                companyId,
                title,
                description,
                location,
                careerMin,
                careerMax,
                employmentType,
                publishedAt,
                expiresAt,
                status,
                postingVersion,
                createdAt,
                updatedAt,
                version);
    }
}
