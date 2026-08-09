package com.jobradar.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import com.jobradar.posting.JobPostingStatus;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ElasticsearchPostingServiceTest {

    private HttpServer server;
    private final AtomicReference<String> indexedQuery = new AtomicReference<>();
    private final List<String> indexedPaths = new CopyOnWriteArrayList<>();
    private JobPosting posting;

    @BeforeEach
    void startServer() throws IOException {
        posting = new JobPosting(
                10L,
                20L,
                "Backend Engineer",
                "Build Kafka systems",
                "Seoul",
                3,
                7,
                "FULL_TIME",
                Instant.parse("2026-08-01T00:00:00Z"),
                null,
                JobPostingStatus.OPEN,
                4,
                Instant.parse("2026-08-01T00:00:00Z"),
                Instant.parse("2026-08-09T00:00:00Z"),
                0);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/jobradar-postings-v1", this::indexContext);
        server.createContext("/jobradar-postings-write", this::indexContext);
        server.createContext("/jobradar-postings-target", this::indexContext);
        server.createContext("/_alias/jobradar-postings-read", this::existingAlias);
        server.createContext("/_alias/jobradar-postings-write", this::existingAlias);
        server.createContext("/jobradar-postings-read/_search", exchange -> respond(
                exchange,
                200,
                """
                {"hits":{"total":{"value":1},"hits":[{
                  "_score":2.5,
                  "_source":{
                    "id":10,"companyId":20,"title":"Backend Engineer",
                    "description":"Build Kafka systems","location":"Seoul",
                    "careerMin":3,"careerMax":7,"employmentType":"FULL_TIME",
                    "publishedAt":"2026-08-01T00:00:00Z","status":"OPEN","postingVersion":4
                  }
                }]}}
                """));
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void indexesWithExternalVersionAndParsesSearchHits() {
        ElasticsearchPostingService service = new ElasticsearchPostingService(
                new SinglePostingRepository(posting),
                new TestSearchReindexStateRepository(),
                JsonMapper.builder().build(),
                Clock.fixed(Instant.parse("2026-08-09T00:00:00Z"), ZoneOffset.UTC),
                "http://127.0.0.1:" + server.getAddress().getPort());
        EventEnvelope event = new EventEnvelope(
                UUID.randomUUID(),
                "posting.updated.v1",
                1,
                Instant.parse("2026-08-09T00:00:00Z"),
                UUID.randomUUID(),
                "JobPosting",
                posting.id(),
                posting.postingVersion(),
                Map.of("postingId", posting.id(), "postingVersion", posting.postingVersion()));

        service.project(event);
        PostingSearchResult result = service.search(new PostingSearchQuery(
                "kafka", 20L, "Seoul", 2, 5, "OPEN", 0, 20));

        assertThat(indexedQuery.get())
                .contains("version=4")
                .contains("version_type=external_gte");
        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items())
                .singleElement()
                .satisfies(hit -> {
                    assertThat(hit.id()).isEqualTo(10L);
                    assertThat(hit.score()).isEqualTo(2.5);
                });
    }

    @Test
    void dualWritesEventsWhileAReindexTargetIsActive() {
        TestSearchReindexStateRepository states = new TestSearchReindexStateRepository();
        states.beginOrResume("jobradar-postings-target", Instant.parse("2026-08-09T00:00:00Z"));
        ElasticsearchPostingService service = new ElasticsearchPostingService(
                new SinglePostingRepository(posting),
                states,
                JsonMapper.builder().build(),
                Clock.fixed(Instant.parse("2026-08-09T00:00:00Z"), ZoneOffset.UTC),
                "http://127.0.0.1:" + server.getAddress().getPort());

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

        assertThat(indexedPaths)
                .contains(
                        "/jobradar-postings-write/_doc/10",
                        "/jobradar-postings-target/_doc/10");
    }

    private void indexContext(HttpExchange exchange) throws IOException {
        if ("HEAD".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
            return;
        }
        indexedPaths.add(exchange.getRequestURI().getPath());
        indexedQuery.set(exchange.getRequestURI().getQuery());
        respond(exchange, 201, "{\"result\":\"created\"}");
    }

    private void existingAlias(HttpExchange exchange) throws IOException {
        if ("HEAD".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
            return;
        }
        respond(exchange, 200, "{\"jobradar-postings-v1\":{\"aliases\":{}}}");
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] value = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, value.length);
        exchange.getResponseBody().write(value);
        exchange.close();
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
