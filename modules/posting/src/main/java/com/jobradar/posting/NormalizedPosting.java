package com.jobradar.posting;

import java.time.Instant;

public record NormalizedPosting(
        long companyId,
        String externalPostingId,
        String sourceItemKey,
        String canonicalUrl,
        String title,
        String description,
        String location,
        Integer careerMin,
        Integer careerMax,
        String careerText,
        String employmentType,
        Instant publishedAt,
        Instant expiresAt,
        String identityFingerprint,
        String contentHash) {

    public NormalizedPosting {
        if (companyId < 1) {
            throw new IllegalArgumentException("Company id must be positive");
        }
        requireText(sourceItemKey, "sourceItemKey");
        requireText(canonicalUrl, "canonicalUrl");
        requireText(title, "title");
        requireText(description, "description");
        requireText(identityFingerprint, "identityFingerprint");
        requireText(contentHash, "contentHash");
        if (careerMin != null && careerMin < 0 || careerMax != null && careerMax < 0) {
            throw new IllegalArgumentException("Career bounds must not be negative");
        }
        if (careerMin != null && careerMax != null && careerMin > careerMax) {
            throw new IllegalArgumentException("Career minimum cannot exceed maximum");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
