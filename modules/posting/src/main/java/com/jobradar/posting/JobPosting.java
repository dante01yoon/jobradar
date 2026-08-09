package com.jobradar.posting;

import java.time.Instant;
import java.util.Objects;

public record JobPosting(
        Long id,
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
        Instant updatedAt,
        long version) {

    public JobPosting {
        if (id != null && id < 1 || companyId < 1) {
            throw new IllegalArgumentException("Posting and company ids must be positive");
        }
        requireText(title, "title");
        requireText(description, "description");
        Objects.requireNonNull(status, "status");
        if (postingVersion < 1 || version < 0) {
            throw new IllegalArgumentException("Posting versions are invalid");
        }
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public static JobPosting create(NormalizedPosting source, Instant now) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(now, "now");
        return new JobPosting(
                null,
                source.companyId(),
                source.title(),
                source.description(),
                source.location(),
                source.careerMin(),
                source.careerMax(),
                source.employmentType(),
                source.publishedAt(),
                source.expiresAt(),
                JobPostingStatus.OPEN,
                1,
                now,
                now,
                0);
    }

    public JobPosting withId(long id) {
        return copy(
                id,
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
                updatedAt,
                version);
    }

    public JobPosting updateFrom(NormalizedPosting source, Instant now) {
        if (companyId != source.companyId()) {
            throw new IllegalArgumentException("Posting company cannot change");
        }
        boolean changed = !Objects.equals(title, source.title())
                || !Objects.equals(description, source.description())
                || !Objects.equals(location, source.location())
                || !Objects.equals(careerMin, source.careerMin())
                || !Objects.equals(careerMax, source.careerMax())
                || !Objects.equals(employmentType, source.employmentType())
                || !Objects.equals(publishedAt, source.publishedAt())
                || !Objects.equals(expiresAt, source.expiresAt());
        if (!changed) {
            return this;
        }
        return copy(
                id,
                source.title(),
                source.description(),
                source.location(),
                source.careerMin(),
                source.careerMax(),
                source.employmentType(),
                source.publishedAt(),
                source.expiresAt(),
                status,
                postingVersion + 1,
                now,
                version);
    }

    public JobPosting reconcileSourceAvailability(boolean hasActiveSource, Instant now) {
        JobPostingStatus target = hasActiveSource ? JobPostingStatus.OPEN : JobPostingStatus.CLOSED;
        if (status == target) {
            return this;
        }
        return copy(
                id,
                title,
                description,
                location,
                careerMin,
                careerMax,
                employmentType,
                publishedAt,
                expiresAt,
                target,
                postingVersion + 1,
                now,
                version);
    }

    private JobPosting copy(
            Long id,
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
            Instant updatedAt,
            long version) {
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

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
