package com.jobradar.posting;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.collection.CollectedPosting;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JobPostingStateTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void onlyContentChangesIncreasePostingVersion() {
        NormalizedPosting first = normalized("Backend Engineer", "Build APIs");
        JobPosting posting = JobPosting.create(first, NOW).withId(10L);

        JobPosting unchanged = posting.updateFrom(first, NOW.plusSeconds(1));
        JobPosting updated = unchanged.updateFrom(
                normalized("Backend Engineer", "Build reliable APIs"), NOW.plusSeconds(2));

        assertThat(unchanged).isEqualTo(posting);
        assertThat(updated.postingVersion()).isEqualTo(2L);
        assertThat(updated.description()).isEqualTo("Build reliable APIs");
    }

    @Test
    void missingProgressionAndReobservationAreDeterministic() {
        NormalizedPosting normalized = normalized("Backend Engineer", "Build APIs");
        JobPostingSource source = JobPostingSource.observeNew(
                        10L, 20L, normalized, 1L, NOW)
                .withId(30L);

        JobPostingSource missingOne = source.markMissing(NOW.plusSeconds(1));
        JobPostingSource missingTwo = missingOne.markMissing(NOW.plusSeconds(2));
        JobPostingSource closed = missingTwo.markMissing(NOW.plusSeconds(3));
        JobPostingSource reobserved = closed.observe(normalized, 5L, NOW.plusSeconds(4));

        assertThat(missingOne.status()).isEqualTo(JobPostingSourceStatus.MISSING_1);
        assertThat(missingTwo.status()).isEqualTo(JobPostingSourceStatus.MISSING_2);
        assertThat(closed.status()).isEqualTo(JobPostingSourceStatus.CLOSED);
        assertThat(closed.markMissing(NOW.plusSeconds(4))).isEqualTo(closed);
        assertThat(reobserved.status()).isEqualTo(JobPostingSourceStatus.ACTIVE);
        assertThat(reobserved.lastSeenGeneration()).isEqualTo(5L);
    }

    @Test
    void canonicalPostingClosesOnlyWhenNoSourceRemainsActive() {
        JobPosting posting = JobPosting.create(
                        normalized("Backend Engineer", "Build APIs"), NOW)
                .withId(10L);

        assertThat(posting.reconcileSourceAvailability(true, NOW.plusSeconds(1)))
                .isEqualTo(posting);
        JobPosting closed = posting.reconcileSourceAvailability(false, NOW.plusSeconds(2));
        JobPosting reopened = closed.reconcileSourceAvailability(true, NOW.plusSeconds(3));

        assertThat(closed.status()).isEqualTo(JobPostingStatus.CLOSED);
        assertThat(closed.postingVersion()).isEqualTo(2L);
        assertThat(reopened.status()).isEqualTo(JobPostingStatus.OPEN);
        assertThat(reopened.postingVersion()).isEqualTo(3L);
    }

    private static NormalizedPosting normalized(String title, String description) {
        return PostingNormalizer.normalize(
                7L,
                new CollectedPosting(
                        "external:42",
                        "42",
                        "https://example.com/jobs/42",
                        "https://example.com/apply/42",
                        title,
                        description,
                        "Remote",
                        "3+ years",
                        "FULL_TIME",
                        NOW,
                        NOW.plusSeconds(3600),
                        Map.of()));
    }
}
