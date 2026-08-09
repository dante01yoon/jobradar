package com.jobradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.JobRadarApiApplication;
import com.jobradar.identity.AccessTokenService;
import com.jobradar.identity.UserAccount;
import com.jobradar.identity.UserAccountRepository;
import com.jobradar.identity.UserRole;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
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
            "spring.flyway.enabled=true",
            "jobradar.identity.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "jobradar.identity.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "jobradar.identity.allowed-origins=http://localhost:3000",
            "jobradar.search.elasticsearch-url=http://127.0.0.1:1"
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

    @Autowired
    UserAccountRepository userAccountRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    AccessTokenService accessTokenService;

    String adminAccessToken;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM dead_letter_events");
        jdbcTemplate.update("DELETE FROM notification_digest_batches");
        jdbcTemplate.update("DELETE FROM daily_skill_stats");
        jdbcTemplate.update("DELETE FROM analytics_posting_events");
        jdbcTemplate.update("DELETE FROM posting_skills");
        jdbcTemplate.update("DELETE FROM analytics_posting_state");
        jdbcTemplate.update("DELETE FROM skills");
        jdbcTemplate.update("DELETE FROM outbox_events");
        jdbcTemplate.update("DELETE FROM notification_delivery_items");
        jdbcTemplate.update("DELETE FROM notification_deliveries");
        jdbcTemplate.update("DELETE FROM notification_channels");
        jdbcTemplate.update("DELETE FROM user_job_alerts");
        jdbcTemplate.update("DELETE FROM notification_schedules");
        jdbcTemplate.update("DELETE FROM refresh_tokens");
        jdbcTemplate.update("DELETE FROM email_verifications");
        jdbcTemplate.update("DELETE FROM watch_subscriptions");
        jdbcTemplate.update("DELETE FROM users");
        jdbcTemplate.update("DELETE FROM crawl_runs");
        jdbcTemplate.update("DELETE FROM job_sources");
        jdbcTemplate.update("DELETE FROM companies");
        adminAccessToken = accessTokenService.issue(persistedUser(
                        "admin@example.com", "admin password value", UserRole.ADMIN))
                .token()
                .value();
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
                .header("Authorization", "Bearer " + adminAccessToken)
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

    @Test
    void adminEndpointsRequireAnAdminBearerToken() throws Exception {
        HttpResponse<String> anonymous = httpClient.send(
                HttpRequest.newBuilder(uri("/api/admin/companies")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        String userToken = accessTokenService.issue(persistedUser(
                        "user@example.com", "ordinary password", UserRole.USER))
                .token()
                .value();
        HttpResponse<String> ordinaryUser = httpClient.send(
                HttpRequest.newBuilder(uri("/api/admin/companies"))
                        .header("Authorization", "Bearer " + userToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(anonymous.statusCode()).isEqualTo(401);
        assertThat(ordinaryUser.statusCode()).isEqualTo(403);
    }

    @Test
    void deadLetterAdminEndpointRequiresAdminRole() throws Exception {
        String userToken = accessTokenService.issue(persistedUser(
                        "dead-letter-user@example.com", "ordinary password", UserRole.USER))
                .token()
                .value();
        HttpResponse<String> anonymous = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/admin/dead-letters")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> ordinaryUser = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/admin/dead-letters"))
                        .header("Authorization", "Bearer " + userToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> admin = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/admin/dead-letters"))
                        .header("Authorization", "Bearer " + adminAccessToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(anonymous.statusCode()).isEqualTo(401);
        assertThat(ordinaryUser.statusCode()).isEqualTo(403);
        assertThat(admin.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(admin.body()).isArray()).isTrue();
    }

    @Test
    void loginUsesSecureCookiesAndRefreshRequiresDoubleSubmitCsrfAndAllowedOrigin()
            throws Exception {
        HttpResponse<String> login = unauthenticatedPost(
                "/api/v1/auth/login",
                "{\"email\":\"admin@example.com\",\"password\":\"admin password value\"}");
        Map<String, String> cookies = cookies(login);

        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(login.body()).get("accessToken").textValue()).isNotBlank();
        assertThat(login.headers().allValues("set-cookie"))
                .anySatisfy(cookie -> assertThat(cookie)
                        .contains("jobradar_refresh=")
                        .contains("HttpOnly")
                        .contains("Secure")
                        .contains("SameSite=Strict"))
                .anySatisfy(cookie -> assertThat(cookie)
                        .contains("jobradar_csrf=")
                        .doesNotContain("HttpOnly"));

        String cookieHeader = cookies.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("; "));
        HttpResponse<String> missingCsrf = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/auth/refresh"))
                        .header("Cookie", cookieHeader)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> badOrigin = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/auth/refresh"))
                        .header("Cookie", cookieHeader)
                        .header("X-CSRF-Token", cookies.get("jobradar_csrf"))
                        .header("Origin", "https://attacker.example")
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> refreshed = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/auth/refresh"))
                        .header("Cookie", cookieHeader)
                        .header("X-CSRF-Token", cookies.get("jobradar_csrf"))
                        .header("Origin", "http://localhost:3000")
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(missingCsrf.statusCode()).isEqualTo(403);
        assertThat(badOrigin.statusCode()).isEqualTo(403);
        assertThat(refreshed.statusCode()).isEqualTo(200);
        assertThat(cookies(refreshed).get("jobradar_refresh"))
                .isNotEqualTo(cookies.get("jobradar_refresh"));
    }

    @Test
    void publicPostingListDoesNotRequireAuthentication() throws Exception {
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(uri("/api/postings?afterId=0&size=1")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(response.body()).isArray()).isTrue();
        assertThat(objectMapper.readTree(response.body()).size()).isLessThanOrEqualTo(1);
    }

    @Test
    void publicAnalyticsEndpointsReturnTypedEmptyResults() throws Exception {
        HttpResponse<String> skills = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/analytics/skills/top")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> careers = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/analytics/career-levels")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(skills.statusCode()).isEqualTo(200);
        assertThat(careers.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(skills.body()).isArray()).isTrue();
        assertThat(objectMapper.readTree(careers.body()).isArray()).isTrue();
    }

    @Test
    void corsPreflightAllowsAuthenticatedMutationMethods() throws Exception {
        for (String method : new String[] {"PUT", "PATCH", "DELETE"}) {
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(uri("/api/v1/watch-subscriptions/1"))
                            .header("Origin", "http://localhost:3000")
                            .header("Access-Control-Request-Method", method)
                            .header("Access-Control-Request-Headers", "authorization,content-type")
                            .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                            .build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("access-control-allow-origin"))
                    .contains("http://localhost:3000");
            assertThat(response.headers().firstValue("access-control-allow-methods"))
                    .hasValueSatisfying(value -> assertThat(value).contains(method));
        }
    }

    @Test
    void searchOutageReturnsStructuredServiceUnavailableInsteadOfBreakingOtherApis()
            throws Exception {
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/job-postings?query=backend")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        JsonNode error = objectMapper.readTree(response.body());

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(error.get("code").textValue()).isEqualTo("SEARCH_UNAVAILABLE");
    }

    @Test
    void watchSubscriptionsAreScopedToTheAuthenticatedUser() throws Exception {
        HttpResponse<String> companyResponse = post(
                "/api/admin/companies", "{\"name\":\"Watched Company\"}", UUID.randomUUID());
        long companyId = objectMapper.readTree(companyResponse.body()).get("id").longValue();
        HttpResponse<String> created = authenticatedPost(
                "/api/v1/watch-subscriptions",
                """
                {
                  "companyId": %d,
                  "location": "Seoul",
                  "careerMin": 2,
                  "careerMax": 5,
                  "jobRoles": ["Backend"],
                  "skills": ["Java", "Kafka"]
                }
                """.formatted(companyId),
                adminAccessToken);
        long watchId = objectMapper.readTree(created.body()).get("id").longValue();
        String otherUserToken = accessTokenService.issue(persistedUser(
                        "other@example.com", "another password", UserRole.USER))
                .token()
                .value();
        HttpResponse<String> otherList = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/watch-subscriptions"))
                        .header("Authorization", "Bearer " + otherUserToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> otherDelete = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/watch-subscriptions/" + watchId))
                        .header("Authorization", "Bearer " + otherUserToken)
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(objectMapper.readTree(otherList.body()).isEmpty()).isTrue();
        assertThat(otherDelete.statusCode()).isEqualTo(404);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM watch_subscriptions", Long.class))
                .isEqualTo(1L);
    }

    @Test
    void emailNotificationChannelStoresOnlyEncryptedDestinationAndReturnsMask()
            throws Exception {
        HttpResponse<String> response = authenticatedPost(
                "/api/v1/notification-channels/email", "", adminAccessToken);
        JsonNode body = objectMapper.readTree(response.body());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.get("type").textValue()).isEqualTo("EMAIL");
        assertThat(body.get("destination").textValue()).isEqualTo("a***@example.com");
        assertThat(response.body()).doesNotContain("admin@example.com");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT encrypted_destination FROM notification_channels", String.class))
                .doesNotContain("admin@example.com");
    }

    private HttpResponse<String> post(String path, String body, UUID correlationId)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header(CorrelationIdFilter.HEADER, correlationId.toString())
                .header("Authorization", "Bearer " + adminAccessToken)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> unauthenticatedPost(String path, String body) throws Exception {
        return httpClient.send(
                HttpRequest.newBuilder(uri(path))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> authenticatedPost(String path, String body, String token)
            throws Exception {
        return httpClient.send(
                HttpRequest.newBuilder(uri(path))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + token)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private Map<String, String> cookies(HttpResponse<?> response) {
        return response.headers().allValues("set-cookie").stream()
                .map(value -> value.substring(0, value.indexOf(';')))
                .map(value -> value.split("=", 2))
                .collect(Collectors.toMap(parts -> parts[0], parts -> parts[1]));
    }

    private UserAccount persistedUser(String email, String password, UserRole role) {
        Instant now = Instant.now();
        return userAccountRepository.save(UserAccount.signup(
                        email, passwordEncoder.encode(password), role, now)
                .verifyEmail(now));
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
