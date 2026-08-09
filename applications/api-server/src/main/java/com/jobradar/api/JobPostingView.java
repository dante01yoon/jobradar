package com.jobradar.api;

import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingStatus;
import java.time.Instant;

public record JobPostingView(
        long id,
        long companyId,
        String title,
        String description,
        String location,
        Integer careerMin,
        Integer careerMax,
        String employmentType,
        Instant publishedAt,
        Instant expiresAt,
        JobPostingStatus status,
        long postingVersion,
        Instant createdAt,
        Instant updatedAt) {

    static JobPostingView from(JobPosting posting) {
        return new JobPostingView(
                posting.id(),
                posting.companyId(),
                posting.title(),
                posting.description(),
                posting.location(),
                posting.careerMin(),
                posting.careerMax(),
                posting.employmentType(),
                posting.publishedAt(),
                posting.expiresAt(),
                posting.status(),
                posting.postingVersion(),
                posting.createdAt(),
                posting.updatedAt());
    }
}
