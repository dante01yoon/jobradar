package com.jobradar.subscription;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public record WatchSubscription(
        Long id,
        long userId,
        long companyId,
        String locationFilter,
        Integer careerMin,
        Integer careerMax,
        boolean enabled,
        Set<String> jobRoles,
        Set<String> skills,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public WatchSubscription {
        if (id != null && id < 1 || userId < 1 || companyId < 1) {
            throw new IllegalArgumentException("Watch subscription ids must be positive");
        }
        locationFilter = normalizeNullable(locationFilter);
        validateCareer(careerMin, careerMax);
        jobRoles = normalizeTerms(jobRoles, "job role");
        skills = normalizeTerms(skills, "skill");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) {
            throw new IllegalArgumentException("Watch subscription version must not be negative");
        }
    }

    public static WatchSubscription create(
            long userId,
            long companyId,
            String locationFilter,
            Integer careerMin,
            Integer careerMax,
            Set<String> jobRoles,
            Set<String> skills,
            Instant now) {
        return new WatchSubscription(
                null,
                userId,
                companyId,
                locationFilter,
                careerMin,
                careerMax,
                true,
                jobRoles,
                skills,
                now,
                now,
                0);
    }

    public WatchSubscription withId(long id) {
        return copy(id, locationFilter, careerMin, careerMax, enabled, jobRoles, skills, updatedAt);
    }

    public WatchSubscription updateFilters(
            String locationFilter,
            Integer careerMin,
            Integer careerMax,
            boolean enabled,
            Instant now) {
        return copy(
                id,
                locationFilter,
                careerMin,
                careerMax,
                enabled,
                jobRoles,
                skills,
                now);
    }

    public WatchSubscription replaceJobRoles(Set<String> roles, Instant now) {
        return copy(id, locationFilter, careerMin, careerMax, enabled, roles, skills, now);
    }

    public WatchSubscription replaceSkills(Set<String> values, Instant now) {
        return copy(id, locationFilter, careerMin, careerMax, enabled, jobRoles, values, now);
    }

    public boolean matches(PostingCandidate posting) {
        if (!enabled || posting.companyId() != companyId) {
            return false;
        }
        String location = normalizeNullable(posting.location());
        if (locationFilter != null && (location == null || !location.contains(locationFilter))) {
            return false;
        }
        if (!careerOverlaps(posting.careerMin(), posting.careerMax())) {
            return false;
        }
        String title = searchable(posting.title());
        if (!jobRoles.isEmpty() && jobRoles.stream().noneMatch(title::contains)) {
            return false;
        }
        String content = title + " " + searchable(posting.description());
        return skills.isEmpty() || skills.stream().anyMatch(content::contains);
    }

    private boolean careerOverlaps(Integer postingMin, Integer postingMax) {
        int effectivePostingMin = postingMin == null ? 0 : postingMin;
        int effectivePostingMax = postingMax == null ? Integer.MAX_VALUE : postingMax;
        int effectiveWatchMin = careerMin == null ? 0 : careerMin;
        int effectiveWatchMax = careerMax == null ? Integer.MAX_VALUE : careerMax;
        return effectivePostingMin <= effectiveWatchMax && effectivePostingMax >= effectiveWatchMin;
    }

    private WatchSubscription copy(
            Long id,
            String locationFilter,
            Integer careerMin,
            Integer careerMax,
            boolean enabled,
            Set<String> jobRoles,
            Set<String> skills,
            Instant updatedAt) {
        return new WatchSubscription(
                id,
                userId,
                companyId,
                locationFilter,
                careerMin,
                careerMax,
                enabled,
                jobRoles,
                skills,
                createdAt,
                updatedAt,
                version);
    }

    private static Set<String> normalizeTerms(Set<String> values, String label) {
        if (values == null) {
            return Set.of();
        }
        Set<String> normalized = values.stream()
                .map(WatchSubscription::normalizeNullable)
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        if (normalized.size() > 50 || normalized.stream().anyMatch(value -> value.length() > 100)) {
            throw new IllegalArgumentException(label + " criteria exceed the supported limit");
        }
        return normalized;
    }

    private static String searchable(String value) {
        String normalized = normalizeNullable(value);
        return normalized == null ? "" : normalized;
    }

    private static String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private static void validateCareer(Integer careerMin, Integer careerMax) {
        if (careerMin != null && careerMin < 0 || careerMax != null && careerMax < 0) {
            throw new IllegalArgumentException("Career filters must not be negative");
        }
        if (careerMin != null && careerMax != null && careerMin > careerMax) {
            throw new IllegalArgumentException("Minimum career cannot exceed maximum career");
        }
    }
}
