package com.jobradar.search;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ElasticsearchPostingService {

    static final String INDEX = "jobradar-postings-v1";
    static final String ALIAS = "jobradar-postings-read";
    private static final Set<String> EVENTS = Set.of(
            "posting.created.v1",
            "posting.updated.v1",
            "posting.closed.v1",
            "posting.reopened.v1");

    private final JobPostingRepository postings;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final URI endpoint;

    public ElasticsearchPostingService(
            JobPostingRepository postings,
            ObjectMapper objectMapper,
            @Value("${jobradar.search.elasticsearch-url:http://localhost:9200}") String endpoint) {
        this.postings = postings;
        this.objectMapper = objectMapper;
        this.endpoint = validatedEndpoint(endpoint);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public void project(EventEnvelope event) {
        if (!EVENTS.contains(event.eventType())) {
            throw new IllegalArgumentException("Unsupported search event: " + event.eventType());
        }
        long postingId = payloadLong(event, "postingId");
        JobPosting posting = postings.findById(postingId)
                .orElseThrow(() -> new NoSuchElementException("Posting not found: " + postingId));
        ensureIndex();
        Map<String, Object> document = document(posting);
        request(
                "PUT",
                "/" + INDEX + "/_doc/" + posting.id()
                        + "?version=" + posting.postingVersion()
                        + "&version_type=external_gte&refresh=false",
                document,
                Set.of(200, 201, 409));
    }

    public PostingSearchResult search(PostingSearchQuery query) {
        ensureIndex();
        List<Map<String, Object>> must = new ArrayList<>();
        List<Map<String, Object>> filter = new ArrayList<>();
        if (query.text() != null && !query.text().isBlank()) {
            must.add(Map.of(
                    "multi_match",
                    Map.of(
                            "query", query.text(),
                            "fields", List.of("title^3", "description"))));
        } else {
            must.add(Map.of("match_all", Map.of()));
        }
        if (query.companyId() != null) {
            filter.add(Map.of("term", Map.of("companyId", query.companyId())));
        }
        if (query.location() != null && !query.location().isBlank()) {
            filter.add(Map.of("term", Map.of("location.keyword", query.location())));
        }
        if (query.status() != null && !query.status().isBlank()) {
            filter.add(Map.of("term", Map.of("status", query.status())));
        }
        if (query.careerMin() != null) {
            filter.add(Map.of(
                    "bool",
                    Map.of("should", List.of(
                            Map.of("range", Map.of("careerMax", Map.of("gte", query.careerMin()))),
                            Map.of("bool", Map.of("must_not", Map.of("exists", Map.of("field", "careerMax"))))),
                            "minimum_should_match", 1)));
        }
        if (query.careerMax() != null) {
            filter.add(Map.of(
                    "bool",
                    Map.of("should", List.of(
                            Map.of("range", Map.of("careerMin", Map.of("lte", query.careerMax()))),
                            Map.of("bool", Map.of("must_not", Map.of("exists", Map.of("field", "careerMin"))))),
                            "minimum_should_match", 1)));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("from", query.page() * query.size());
        body.put("size", query.size());
        body.put("track_total_hits", true);
        body.put("query", Map.of("bool", Map.of("must", must, "filter", filter)));
        body.put("sort", List.of(Map.of("publishedAt", Map.of("order", "desc", "missing", "_last")), "_score"));
        JsonNode response = request("POST", "/" + ALIAS + "/_search", body, Set.of(200));
        return parseSearch(response, query);
    }

    public void ensureIndex() {
        HttpResponse<String> head = raw("HEAD", "/" + INDEX, null);
        if (head.statusCode() == 200) {
            return;
        }
        if (head.statusCode() != 404) {
            throw failure("Elasticsearch index check failed", head.statusCode());
        }
        Map<String, Object> definition = Map.of(
                "settings",
                Map.of("analysis", Map.of("analyzer", Map.of(
                        "jobradar_nori",
                        Map.of("type", "custom", "tokenizer", "nori_tokenizer", "filter", List.of("lowercase"))))),
                "mappings",
                Map.of("properties", Map.ofEntries(
                        Map.entry("id", Map.of("type", "long")),
                        Map.entry("companyId", Map.of("type", "long")),
                        Map.entry("title", Map.of(
                                "type", "text",
                                "analyzer", "jobradar_nori",
                                "fields", Map.of("keyword", Map.of("type", "keyword")))),
                        Map.entry("description", Map.of("type", "text", "analyzer", "jobradar_nori")),
                        Map.entry("location", Map.of(
                                "type", "text",
                                "fields", Map.of("keyword", Map.of("type", "keyword")))),
                        Map.entry("careerMin", Map.of("type", "integer")),
                        Map.entry("careerMax", Map.of("type", "integer")),
                        Map.entry("employmentType", Map.of("type", "keyword")),
                        Map.entry("publishedAt", Map.of("type", "date")),
                        Map.entry("expiresAt", Map.of("type", "date")),
                        Map.entry("status", Map.of("type", "keyword")),
                        Map.entry("postingVersion", Map.of("type", "long")))),
                "aliases",
                Map.of(ALIAS, Map.of()));
        HttpResponse<String> created = raw("PUT", "/" + INDEX, definition);
        boolean alreadyExists = created.statusCode() == 400
                && created.body() != null
                && created.body().contains("resource_already_exists_exception");
        if (created.statusCode() != 200 && !alreadyExists) {
            throw failure("Elasticsearch index creation failed", created.statusCode());
        }
    }

    private PostingSearchResult parseSearch(JsonNode response, PostingSearchQuery query) {
        long total = response.path("hits").path("total").path("value").asLong();
        List<PostingSearchHit> items = new ArrayList<>();
        for (JsonNode hit : response.path("hits").path("hits")) {
            JsonNode source = hit.path("_source");
            items.add(new PostingSearchHit(
                    source.path("id").asLong(),
                    source.path("companyId").asLong(),
                    source.path("title").asText(),
                    source.path("description").asText(),
                    nullableText(source, "location"),
                    nullableInt(source, "careerMin"),
                    nullableInt(source, "careerMax"),
                    nullableText(source, "employmentType"),
                    nullableInstant(source, "publishedAt"),
                    nullableInstant(source, "expiresAt"),
                    source.path("status").asText(),
                    source.path("postingVersion").asLong(),
                    hit.path("_score").isNumber() ? hit.path("_score").asDouble() : 0.0));
        }
        return new PostingSearchResult(total, query.page(), query.size(), items);
    }

    private JsonNode request(String method, String path, Object body, Set<Integer> allowed) {
        HttpResponse<String> response = raw(method, path, body);
        if (!allowed.contains(response.statusCode())) {
            throw failure("Elasticsearch request failed", response.statusCode());
        }
        try {
            return response.body() == null || response.body().isBlank()
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(response.body());
        } catch (JacksonException exception) {
            throw new SearchUnavailableException("Elasticsearch response was invalid", exception);
        }
    }

    private HttpResponse<String> raw(String method, String path, Object body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint.resolve(path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json");
            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json").method(
                        method,
                        HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
            }
            return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException exception) {
            throw new SearchUnavailableException("Elasticsearch timed out", exception);
        } catch (IOException exception) {
            throw new SearchUnavailableException("Elasticsearch is unavailable", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SearchUnavailableException("Elasticsearch request was interrupted", exception);
        }
    }

    private static Map<String, Object> document(JobPosting posting) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", posting.id());
        value.put("companyId", posting.companyId());
        value.put("title", posting.title());
        value.put("description", posting.description());
        put(value, "location", posting.location());
        put(value, "careerMin", posting.careerMin());
        put(value, "careerMax", posting.careerMax());
        put(value, "employmentType", posting.employmentType());
        put(value, "publishedAt", posting.publishedAt());
        put(value, "expiresAt", posting.expiresAt());
        value.put("status", posting.status().name());
        value.put("postingVersion", posting.postingVersion());
        return value;
    }

    private static void put(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    private static URI validatedEndpoint(String value) {
        URI uri = URI.create(value.endsWith("/") ? value : value + "/");
        if (uri.getHost() == null || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))) {
            throw new IllegalArgumentException("Elasticsearch URL is invalid");
        }
        return uri;
    }

    private static long payloadLong(EventEnvelope event, String key) {
        Object value = event.payload().get(key);
        if (value instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        throw new IllegalArgumentException("Posting event requires " + key);
    }

    private static RuntimeException failure(String message, int status) {
        return new SearchUnavailableException(message + " (HTTP " + status + ")");
    }

    private static String nullableText(JsonNode source, String field) {
        JsonNode node = source.get(field);
        return node == null || node.isNull() ? null : node.asText();
    }

    private static Integer nullableInt(JsonNode source, String field) {
        JsonNode node = source.get(field);
        return node == null || node.isNull() ? null : node.asInt();
    }

    private static Instant nullableInstant(JsonNode source, String field) {
        String value = nullableText(source, field);
        return value == null ? null : Instant.parse(value);
    }

    public static final class SearchUnavailableException extends RuntimeException {
        public SearchUnavailableException(String message) {
            super(message);
        }

        public SearchUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
