package com.jobradar.posting;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.collection.CollectedPosting;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PostingNormalizerTest {

    @Test
    void removesTrackingParametersAndNormalizesTheCanonicalUrl() {
        NormalizedPosting normalized = PostingNormalizer.normalize(
                7L,
                posting(
                        "Backend Engineer",
                        "Build APIs",
                        "3+ years",
                        "https://EXAMPLE.com:443/jobs/42?utm_source=mail&team=platform&ref=home"));

        assertThat(normalized.canonicalUrl())
                .isEqualTo("https://example.com/jobs/42?team=platform");
    }

    @Test
    void identityAndContentHashesChangeIndependently() {
        NormalizedPosting baseline = PostingNormalizer.normalize(
                7L,
                posting(
                        "Backend Engineer",
                        "Build APIs",
                        "3+ years",
                        "https://example.com/jobs/42"));
        NormalizedPosting contentChanged = PostingNormalizer.normalize(
                7L,
                posting(
                        "Backend Engineer",
                        "Build distributed APIs",
                        "5+ years",
                        "https://example.com/jobs/42"));
        NormalizedPosting identityChanged = PostingNormalizer.normalize(
                7L,
                posting(
                        "Platform Engineer",
                        "Build APIs",
                        "3+ years",
                        "https://example.com/jobs/42"));

        assertThat(contentChanged.identityFingerprint()).isEqualTo(baseline.identityFingerprint());
        assertThat(contentChanged.contentHash()).isNotEqualTo(baseline.contentHash());
        assertThat(identityChanged.identityFingerprint()).isNotEqualTo(baseline.identityFingerprint());
        assertThat(identityChanged.contentHash()).isEqualTo(baseline.contentHash());
    }

    private static CollectedPosting posting(
            String title, String description, String career, String applyUrl) {
        return new CollectedPosting(
                "external:42",
                "42",
                "https://example.com/careers/42?utm_campaign=test",
                applyUrl,
                title,
                description,
                "New York, NY",
                career,
                "FULL_TIME",
                Instant.parse("2026-08-01T00:00:00Z"),
                Instant.parse("2026-09-01T00:00:00Z"),
                Map.of());
    }
}
