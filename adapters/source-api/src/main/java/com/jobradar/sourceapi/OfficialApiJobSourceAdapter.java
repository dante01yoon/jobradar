package com.jobradar.sourceapi;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectionFailureException;
import com.jobradar.collection.CollectionRequest;
import com.jobradar.collection.CollectionResult;
import com.jobradar.collection.ExternalSourceRateLimiter;
import com.jobradar.collection.JobSourceAdapter;
import com.jobradar.collection.SourceItemKeyFactory;
import com.jobradar.company.SourceType;
import com.jobradar.scheduling.CrawlResult;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class OfficialApiJobSourceAdapter implements JobSourceAdapter {

    private static final Pattern BOARD_NAME = Pattern.compile("[A-Za-z0-9_-]{1,100}");
    private static final int MAX_RESPONSE_BYTES = 20 * 1024 * 1024;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final int DEFAULT_RATE_LIMIT_CAPACITY = 5;
    private static final Duration DEFAULT_RATE_LIMIT_REFILL_PERIOD = Duration.ofMinutes(1);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final ExternalSourceRateLimiter rateLimiter;

    @Autowired
    public OfficialApiJobSourceAdapter(
            ObjectMapper objectMapper, ExternalSourceRateLimiter rateLimiter) {
        this(
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build(),
                rateLimiter);
    }

    OfficialApiJobSourceAdapter(ObjectMapper objectMapper) {
        this(objectMapper, (sourceKey, capacity, refillPeriod) -> true);
    }

    OfficialApiJobSourceAdapter(
            ObjectMapper objectMapper,
            HttpClient httpClient,
            ExternalSourceRateLimiter rateLimiter) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public SourceType supports() {
        return SourceType.API;
    }

    @Override
    public CollectionResult collect(CollectionRequest request) {
        Provider provider = provider(request.sourceConfiguration().get("provider"));
        String board = board(request.sourceConfiguration().get("board"));
        RateLimitPolicy policy = rateLimitPolicy(request.sourceConfiguration());
        boolean permitted = rateLimiter.tryAcquire(
                "api:" + provider.name().toLowerCase(Locale.ROOT) + ":" + board,
                policy.capacity(),
                policy.refillPeriod());
        if (!permitted) {
            throw new CollectionFailureException(
                    "SOURCE_RATE_LIMITED",
                    "Official job API request was held by the source rate limiter",
                    true);
        }
        URI endpoint = provider.endpoint(board);
        HttpRequest httpRequest = HttpRequest.newBuilder(endpoint)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", "JobRadar/0.1 (+https://github.com/jobradar)")
                .GET()
                .build();
        try {
            HttpResponse<byte[]> response =
                    httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
            requireSuccess(response.statusCode(), provider);
            if (response.body().length > MAX_RESPONSE_BYTES) {
                throw new CollectionFailureException(
                        "API_RESPONSE_TOO_LARGE",
                        "Official job API response exceeded 20 MiB",
                        false);
            }
            return parse(provider, board, response.body());
        } catch (HttpTimeoutException exception) {
            throw new CollectionFailureException(
                    "API_TIMEOUT", "Official job API timed out", true, exception);
        } catch (IOException exception) {
            throw new CollectionFailureException(
                    "API_IO_FAILURE", "Official job API could not be reached", true, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CollectionFailureException(
                    "API_INTERRUPTED", "Official job API call was interrupted", true, exception);
        }
    }

    CollectionResult parse(Provider provider, String board, byte[] response) {
        try {
            List<CollectedPosting> postings = switch (provider) {
                case ASHBY -> parseAshby(board, response);
                case GREENHOUSE -> parseGreenhouse(board, response);
            };
            LinkedHashMap<String, CollectedPosting> unique = new LinkedHashMap<>();
            postings.forEach(posting -> unique.putIfAbsent(posting.sourceItemKey(), posting));
            return new CollectionResult(
                    CrawlResult.FULL_SUCCESS,
                    List.copyOf(unique.values()),
                    "official-api:" + provider.name().toLowerCase(Locale.ROOT) + ":v1");
        } catch (JacksonException | IllegalArgumentException exception) {
            if (exception instanceof CollectionFailureException failure) {
                throw failure;
            }
            throw new CollectionFailureException(
                    "API_RESPONSE_INVALID",
                    "Official job API returned an incompatible response",
                    false,
                    exception);
        }
    }

    private List<CollectedPosting> parseAshby(String board, byte[] response)
            throws JacksonException {
        AshbyDocument document = objectMapper.readValue(response, AshbyDocument.class);
        if (document.jobs() == null) {
            throw new IllegalArgumentException("Ashby jobs are missing");
        }
        List<CollectedPosting> postings = new ArrayList<>();
        for (AshbyJob job : document.jobs()) {
            if (Boolean.FALSE.equals(job.isListed())) {
                continue;
            }
            String externalId = externalId(job.jobUrl());
            String sourceUrl = requiredUrl(job.jobUrl(), "Ashby job URL");
            String applyUrl = nullableUrl(job.applyUrl());
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("provider", "ASHBY");
            raw.put("board", board);
            putIfText(raw, "department", job.department());
            putIfText(raw, "team", job.team());
            putIfText(raw, "workplaceType", job.workplaceType());
            postings.add(new CollectedPosting(
                    SourceItemKeyFactory.create(externalId, sourceUrl, applyUrl, job.title()),
                    externalId,
                    SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                    applyUrl == null ? null : SourceItemKeyFactory.canonicalizeUrl(applyUrl),
                    requiredText(job.title(), "Ashby title"),
                    description(job.descriptionPlain(), job.descriptionHtml(), job.title()),
                    job.location(),
                    null,
                    job.employmentType(),
                    parseInstant(job.publishedAt()),
                    null,
                    raw));
        }
        return postings;
    }

    private List<CollectedPosting> parseGreenhouse(String board, byte[] response)
            throws JacksonException {
        GreenhouseDocument document = objectMapper.readValue(response, GreenhouseDocument.class);
        if (document.jobs() == null) {
            throw new IllegalArgumentException("Greenhouse jobs are missing");
        }
        List<CollectedPosting> postings = new ArrayList<>();
        for (GreenhouseJob job : document.jobs()) {
            String externalId = Long.toString(job.id());
            String sourceUrl = requiredUrl(job.absoluteUrl(), "Greenhouse job URL");
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("provider", "GREENHOUSE");
            raw.put("board", board);
            putIfText(raw, "updatedAt", job.updatedAt());
            if (job.departments() != null) {
                raw.put(
                        "departments",
                        job.departments().stream()
                                .map(GreenhouseDepartment::name)
                                .filter(value -> value != null && !value.isBlank())
                                .toList());
            }
            postings.add(new CollectedPosting(
                    SourceItemKeyFactory.create(externalId, sourceUrl, sourceUrl, job.title()),
                    externalId,
                    SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                    SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                    requiredText(job.title(), "Greenhouse title"),
                    description(null, job.content(), job.title()),
                    job.location() == null ? null : job.location().name(),
                    null,
                    null,
                    null,
                    null,
                    raw));
        }
        return postings;
    }

    private static void requireSuccess(int status, Provider provider) {
        if (status >= 200 && status < 300) {
            return;
        }
        if (status == 429 || status >= 500) {
            throw new CollectionFailureException(
                    "API_TEMPORARY_HTTP_" + status,
                    provider + " job API returned HTTP " + status,
                    true);
        }
        throw new CollectionFailureException(
                "API_PERMANENT_HTTP_" + status,
                provider + " job API returned HTTP " + status,
                false);
    }

    private static Provider provider(Object configured) {
        if (!(configured instanceof String value) || value.isBlank()) {
            throw new CollectionFailureException(
                    "API_PROVIDER_MISSING", "API provider is required", false);
        }
        try {
            return Provider.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new CollectionFailureException(
                    "API_PROVIDER_UNSUPPORTED", "Unsupported API provider", false, exception);
        }
    }

    private static String board(Object configured) {
        if (!(configured instanceof String value) || !BOARD_NAME.matcher(value).matches()) {
            throw new CollectionFailureException(
                    "API_BOARD_INVALID", "API board name is invalid", false);
        }
        return value;
    }

    private static RateLimitPolicy rateLimitPolicy(Map<String, Object> configuration) {
        int capacity = positiveInt(
                configuration.get("rateLimitCapacity"),
                DEFAULT_RATE_LIMIT_CAPACITY,
                1_000,
                "rateLimitCapacity");
        int refillSeconds = positiveInt(
                configuration.get("rateLimitRefillSeconds"),
                Math.toIntExact(DEFAULT_RATE_LIMIT_REFILL_PERIOD.toSeconds()),
                86_400,
                "rateLimitRefillSeconds");
        return new RateLimitPolicy(capacity, Duration.ofSeconds(refillSeconds));
    }

    private static int positiveInt(Object configured, int defaultValue, int maximum, String name) {
        if (configured == null) {
            return defaultValue;
        }
        if (!(configured instanceof Number number)) {
            throw new CollectionFailureException(
                    "API_RATE_LIMIT_INVALID", name + " must be a number", false);
        }
        long value = number.longValue();
        if (value <= 0 || value > maximum || number.doubleValue() != value) {
            throw new CollectionFailureException(
                    "API_RATE_LIMIT_INVALID", name + " is outside its safe range", false);
        }
        return Math.toIntExact(value);
    }

    private static String description(String plain, String html, String fallback) {
        if (plain != null && !plain.isBlank()) {
            return plain;
        }
        if (html != null && !html.isBlank()) {
            String text = Jsoup.parse(html).text();
            if (!text.isBlank()) {
                return text;
            }
        }
        return requiredText(fallback, "job description");
    }

    private static String externalId(String url) {
        URI uri = URI.create(requiredUrl(url, "job URL"));
        String path = uri.getPath();
        int separator = path.lastIndexOf('/');
        return separator >= 0 ? path.substring(separator + 1) : path;
    }

    private static String requiredUrl(String value, String label) {
        String url = requiredText(value, label);
        URI uri = URI.create(url);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException(label + " must be HTTPS");
        }
        return url;
    }

    private static String nullableUrl(String value) {
        return value == null || value.isBlank() ? null : requiredUrl(value, "apply URL");
    }

    private static String requiredText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    private static Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException exception) {
            return java.time.OffsetDateTime.parse(value).toInstant();
        }
    }

    private static void putIfText(Map<String, Object> target, String key, String value) {
        if (value != null && !value.isBlank()) {
            target.put(key, value);
        }
    }

    enum Provider {
        ASHBY {
            @Override
            URI endpoint(String board) {
                return URI.create("https://api.ashbyhq.com/posting-api/job-board/" + board);
            }
        },
        GREENHOUSE {
            @Override
            URI endpoint(String board) {
                return URI.create("https://boards-api.greenhouse.io/v1/boards/"
                        + board
                        + "/jobs?content=true");
            }
        };

        abstract URI endpoint(String board);
    }

    private record RateLimitPolicy(int capacity, Duration refillPeriod) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    private record AshbyDocument(String apiVersion, List<AshbyJob> jobs) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    private record AshbyJob(
            String title,
            String location,
            String department,
            String team,
            Boolean isListed,
            Boolean isRemote,
            String workplaceType,
            String descriptionHtml,
            String descriptionPlain,
            String publishedAt,
            String employmentType,
            String jobUrl,
            String applyUrl) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    private record GreenhouseDocument(List<GreenhouseJob> jobs) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    private record GreenhouseJob(
            long id,
            String title,
            @com.fasterxml.jackson.annotation.JsonProperty("absolute_url") String absoluteUrl,
            String content,
            GreenhouseLocation location,
            @com.fasterxml.jackson.annotation.JsonProperty("updated_at") String updatedAt,
            List<GreenhouseDepartment> departments) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    private record GreenhouseLocation(String name) {}

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    private record GreenhouseDepartment(long id, String name) {}
}
