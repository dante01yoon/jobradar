package com.jobradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.JobRadarApiApplication;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        classes = JobRadarApiApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "spring.flyway.enabled=true"
        })
class ApiServerIntegrationTest {

    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.10")
            .withDatabaseName("jobradar")
            .withUsername("jobradar")
            .withPassword("jobradar-test");

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
    }

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM outbox_events");
        jdbcTemplate.update("DELETE FROM crawl_runs");
        jdbcTemplate.update("DELETE FROM job_sources");
        jdbcTemplate.update("DELETE FROM companies");
    }

    @Test
    void createsFoundationResourcesAndPreservesCorrelationId() throws Exception {
        UUID correlationId = UUID.randomUUID();
        HttpResponse<String> companyResponse = post(
                "/api/admin/companies", "{\"name\":\"API Company\"}", correlationId);
        JsonNode company = objectMapper.readTree(companyResponse.body());
        long companyId = company.get("id").longValue();

        HttpResponse<String> sourceResponse = post(
                "/api/admin/job-sources",
                """
                {
                  "companyId": %d,
                  "sourceType": "FIXTURE",
                  "externalCompanyKey": "api-fixture",
                  "configuration": {"fixture": "fixtures/openai-jobs.json"},
                  "crawlIntervalSeconds": 3600
                }
                """.formatted(companyId),
                correlationId);
        long sourceId = objectMapper.readTree(sourceResponse.body()).get("id").longValue();
        HttpResponse<String> crawlResponse = post(
                "/api/admin/job-sources/" + sourceId + "/crawl", "", correlationId);

        assertThat(companyResponse.statusCode()).isEqualTo(201);
        assertThat(sourceResponse.statusCode()).isEqualTo(201);
        assertThat(crawlResponse.statusCode()).isEqualTo(202);
        assertThat(crawlResponse.headers().firstValue(CorrelationIdFilter.HEADER))
                .contains(correlationId.toString());
        JsonNode crawl = objectMapper.readTree(crawlResponse.body());
        assertThat(crawl.get("jobSourceId").longValue()).isEqualTo(sourceId);
        assertThat(crawl.get("status").textValue()).isEqualTo("REQUESTED");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM outbox_events WHERE event_type = 'crawl.requested.v1'",
                        Long.class))
                .isEqualTo(1L);
    }

    @Test
    void returnsStructuredErrorWithGeneratedCorrelationId() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/admin/crawl-runs/999999"))
                .GET()
                .build();

        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode error = objectMapper.readTree(response.body());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(error.get("code").textValue()).isEqualTo("NOT_FOUND");
        assertThat(error.get("correlationId").textValue()).isNotBlank();
        assertThat(response.headers().firstValue(CorrelationIdFilter.HEADER)).isPresent();
    }

    private HttpResponse<String> post(String path, String body, UUID correlationId)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header(CorrelationIdFilter.HEADER, correlationId.toString())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
