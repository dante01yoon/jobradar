package com.jobradar.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import com.jobradar.posting.JobPostingStatus;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.json.JsonMapper;

@EnabledIfEnvironmentVariable(named = "LIVE_ELASTICSEARCH_TESTS", matches = "true")
class ElasticsearchLiveIntegrationTest {

    private static final String ENDPOINT = "http://127.0.0.1:9200";
    private static final String REINDEX_TARGET = "jobradar-postings-1786233600000";
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    @AfterEach
    void deleteIndex() throws Exception {
        request("DELETE", "/" + ElasticsearchPostingService.INDEX + ","
                + REINDEX_TARGET + "?ignore_unavailable=true");
    }

    @Test
    void indexesAndSearchesKoreanTextWithNoriAndExternalVersioning() throws Exception {
        JobPosting posting = new JobPosting(
                91001L,
                92001L,
                "분산 시스템 백엔드 엔지니어",
                "카프카 기반 대규모 채용 플랫폼을 개발합니다",
                "서울",
                3,
                8,
                "FULL_TIME",
                Instant.parse("2026-08-01T00:00:00Z"),
                null,
                JobPostingStatus.OPEN,
                7,
                Instant.parse("2026-08-01T00:00:00Z"),
                Instant.parse("2026-08-09T00:00:00Z"),
                0);
        ElasticsearchPostingService service = new ElasticsearchPostingService(
                new SinglePostingRepository(posting),
                new TestSearchReindexStateRepository(),
                JsonMapper.builder().build(),
                Clock.fixed(Instant.parse("2026-08-09T00:00:00Z"), ZoneOffset.UTC),
                ENDPOINT);

        service.project(new EventEnvelope(
                UUID.randomUUID(),
                "posting.updated.v1",
                1,
                Instant.parse("2026-08-09T00:00:00Z"),
                UUID.randomUUID(),
                "JobPosting",
                posting.id(),
                posting.postingVersion(),
                Map.of("postingId", posting.id(), "postingVersion", posting.postingVersion())));
        request("POST", "/" + ElasticsearchPostingService.INDEX + "/_refresh");

        PostingSearchResult result = service.search(new PostingSearchQuery(
                "분산시스템", posting.companyId(), "서울", 4, 6, "OPEN", 0, 20));
        SearchReindexResult reindex = service.reindex();
        service.project(new EventEnvelope(
                UUID.randomUUID(),
                "posting.updated.v1",
                1,
                Instant.parse("2026-08-09T00:01:00Z"),
                UUID.randomUUID(),
                "JobPosting",
                posting.id(),
                posting.postingVersion(),
                Map.of("postingId", posting.id(), "postingVersion", posting.postingVersion())));
        request("POST", "/" + ElasticsearchPostingService.WRITE_ALIAS + "/_refresh");
        PostingSearchResult afterReindex = service.search(new PostingSearchQuery(
                "백엔드", posting.companyId(), "서울", null, null, "OPEN", 0, 20));

        assertThat(result.total()).isEqualTo(1);
        assertThat(reindex.indexedPostings()).isEqualTo(1);
        assertThat(reindex.targetIndex()).startsWith("jobradar-postings-");
        assertThat(afterReindex.total()).isEqualTo(1);
        assertThat(result.items())
                .singleElement()
                .satisfies(hit -> {
                    assertThat(hit.id()).isEqualTo(posting.id());
                    assertThat(hit.postingVersion()).isEqualTo(7);
                    assertThat(hit.title()).contains("백엔드");
                });
    }

    private void request(String method, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isBetween(200, 299);
    }

    private record SinglePostingRepository(JobPosting posting) implements JobPostingRepository {
        @Override
        public JobPosting save(JobPosting value) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<JobPosting> findById(long id) {
            return id == posting.id() ? Optional.of(posting) : Optional.empty();
        }

        @Override
        public List<JobPosting> findAll() {
            return List.of(posting);
        }
    }
}
