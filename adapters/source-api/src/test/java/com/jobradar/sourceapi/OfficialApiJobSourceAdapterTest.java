package com.jobradar.sourceapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.jobradar.collection.CollectionFailureException;
import com.jobradar.collection.CollectionRequest;
import com.jobradar.scheduling.CrawlResult;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.json.JsonMapper;

class OfficialApiJobSourceAdapterTest {

    private final OfficialApiJobSourceAdapter adapter =
            new OfficialApiJobSourceAdapter(JsonMapper.builder().build());

    @Test
    void parsesAshbyAndKeepsStableExternalIdentity() {
        String json = """
                {
                  "apiVersion": "1",
                  "jobs": [
                    {
                      "title": "Backend Engineer",
                      "location": "San Francisco",
                      "department": "Engineering",
                      "team": "Platform",
                      "isListed": true,
                      "workplaceType": "Hybrid",
                      "descriptionPlain": "Build reliable Java and Kafka systems",
                      "publishedAt": "2026-08-01T12:00:00+00:00",
                      "employmentType": "FullTime",
                      "jobUrl": "https://jobs.ashbyhq.com/example/11111111-1111-1111-1111-111111111111",
                      "applyUrl": "https://jobs.ashbyhq.com/example/11111111-1111-1111-1111-111111111111/application"
                    },
                    {
                      "title": "Hidden role",
                      "isListed": false,
                      "descriptionPlain": "hidden",
                      "jobUrl": "https://jobs.ashbyhq.com/example/hidden"
                    }
                  ]
                }
                """;

        var result = adapter.parse(
                OfficialApiJobSourceAdapter.Provider.ASHBY,
                "example",
                json.getBytes(StandardCharsets.UTF_8));

        assertThat(result.result()).isEqualTo(CrawlResult.FULL_SUCCESS);
        assertThat(result.postings())
                .singleElement()
                .satisfies(posting -> {
                    assertThat(posting.sourceItemKey())
                            .isEqualTo("external:11111111-1111-1111-1111-111111111111");
                    assertThat(posting.description()).contains("Java and Kafka");
                    assertThat(posting.rawPayload()).containsEntry("provider", "ASHBY");
                });
    }

    @Test
    void parsesGreenhouseHtmlAndUsesPublishedJobId() {
        String json = """
                {
                  "jobs": [{
                    "id": 123456,
                    "title": "Platform Engineer",
                    "absolute_url": "https://job-boards.greenhouse.io/example/jobs/123456?gh_src=test",
                    "content": "<p>Build &amp; operate <strong>cloud systems</strong></p>",
                    "location": {"name": "Remote"},
                    "updated_at": "2026-08-01T12:00:00-04:00",
                    "departments": [{"id": 1, "name": "Engineering"}]
                  }]
                }
                """;

        var result = adapter.parse(
                OfficialApiJobSourceAdapter.Provider.GREENHOUSE,
                "example",
                json.getBytes(StandardCharsets.UTF_8));

        assertThat(result.postings())
                .singleElement()
                .satisfies(posting -> {
                    assertThat(posting.sourceItemKey()).isEqualTo("external:123456");
                    assertThat(posting.sourceUrl()).doesNotContain("gh_src");
                    assertThat(posting.description()).isEqualTo("Build & operate cloud systems");
                    assertThat(posting.rawPayload())
                            .containsEntry("departments", java.util.List.of("Engineering"));
                });
    }

    @Test
    void deniesExternalCallWhenRateLimiterCannotGrantPermit() {
        HttpClient httpClient = mock(HttpClient.class);
        OfficialApiJobSourceAdapter denied = new OfficialApiJobSourceAdapter(
                JsonMapper.builder().build(),
                httpClient,
                (sourceKey, capacity, refillPeriod) -> false);

        assertThatThrownBy(() -> denied.collect(new CollectionRequest(
                        1L,
                        1L,
                        1L,
                        UUID.randomUUID(),
                        Map.of("provider", "ASHBY", "board", "openai"))))
                .isInstanceOfSatisfying(CollectionFailureException.class, failure -> {
                    assertThat(failure.code()).isEqualTo("SOURCE_RATE_LIMITED");
                    assertThat(failure.retryable()).isTrue();
                });
        verifyNoInteractions(httpClient);
    }

    @Test
    void rejectsUnsafeRateLimitConfiguration() {
        assertThatThrownBy(() -> adapter.collect(new CollectionRequest(
                        1L,
                        1L,
                        1L,
                        UUID.randomUUID(),
                        Map.of(
                                "provider", "ASHBY",
                                "board", "openai",
                                "rateLimitCapacity", 0))))
                .isInstanceOfSatisfying(CollectionFailureException.class, failure -> {
                    assertThat(failure.code()).isEqualTo("API_RATE_LIMIT_INVALID");
                    assertThat(failure.retryable()).isFalse();
                });
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "LIVE_SOURCE_TESTS", matches = "true")
    void collectsThreeCurrentOfficialCompanyBoards() {
        assertLive("ASHBY", "openai", 1);
        assertLive("ASHBY", "linear", 1);
        assertLive("GREENHOUSE", "cloudflare", 1);
    }

    private void assertLive(String provider, String board, int minimumJobs) {
        var result = adapter.collect(new CollectionRequest(
                1L,
                1L,
                1L,
                UUID.randomUUID(),
                Map.of("provider", provider, "board", board)));

        assertThat(result.result()).isEqualTo(CrawlResult.FULL_SUCCESS);
        assertThat(result.postings()).hasSizeGreaterThanOrEqualTo(minimumJobs);
        assertThat(result.postings())
                .allSatisfy(posting -> {
                    assertThat(posting.sourceItemKey()).isNotBlank();
                    assertThat(posting.sourceUrl()).startsWith("https://");
                    assertThat(posting.title()).isNotBlank();
                    assertThat(posting.description()).isNotBlank();
                });
    }
}
