package com.jobradar.fixture;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectionFailureException;
import com.jobradar.collection.CollectionRequest;
import com.jobradar.collection.CollectionResult;
import com.jobradar.collection.JobSourceAdapter;
import com.jobradar.collection.SourceItemKeyFactory;
import com.jobradar.company.SourceType;
import com.jobradar.scheduling.CrawlResult;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class FixtureJobSourceAdapter implements JobSourceAdapter {

    private final ObjectMapper objectMapper;

    public FixtureJobSourceAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public SourceType supports() {
        return SourceType.FIXTURE;
    }

    @Override
    public CollectionResult collect(CollectionRequest request) {
        Object configuredPath = request.sourceConfiguration().get("fixture");
        if (!(configuredPath instanceof String path) || path.isBlank()) {
            throw new CollectionFailureException(
                    "FIXTURE_PATH_MISSING", "Fixture path is required", false);
        }
        ClassPathResource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            throw new CollectionFailureException(
                    "FIXTURE_NOT_FOUND", "Fixture does not exist: " + path, false);
        }
        try (InputStream input = resource.getInputStream()) {
            FixtureDocument document = objectMapper.readValue(input, FixtureDocument.class);
            return toResult(document, path);
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof CollectionFailureException failure) {
                throw failure;
            }
            throw new CollectionFailureException(
                    "FIXTURE_INVALID", "Fixture cannot be parsed: " + path, false, exception);
        }
    }

    private static CollectionResult toResult(FixtureDocument document, String path) {
        if (document == null || document.postings() == null) {
            throw new CollectionFailureException(
                    "FIXTURE_INVALID", "Fixture postings are required: " + path, false);
        }
        CrawlResult result;
        try {
            result = CrawlResult.valueOf(document.result());
        } catch (RuntimeException exception) {
            throw new CollectionFailureException(
                    "FIXTURE_INVALID", "Fixture result is invalid: " + path, false, exception);
        }
        LinkedHashMap<String, CollectedPosting> unique = new LinkedHashMap<>();
        for (FixturePosting posting : document.postings()) {
            CollectedPosting collected = posting.toCollected(path);
            unique.putIfAbsent(collected.sourceItemKey(), collected);
        }
        return new CollectionResult(result, List.copyOf(unique.values()), document.adapterVersion());
    }

    private record FixtureDocument(
            String adapterVersion, String result, List<FixturePosting> postings) {}

    private record FixturePosting(
            String externalPostingId,
            String sourceUrl,
            String applyUrl,
            String title,
            String description,
            String location,
            String career,
            String employmentType,
            String publishedAt,
            String expiresAt) {

        CollectedPosting toCollected(String fixturePath) {
            Objects.requireNonNull(sourceUrl, "sourceUrl");
            String sourceItemKey = SourceItemKeyFactory.create(
                    externalPostingId, sourceUrl, applyUrl, title);
            return new CollectedPosting(
                    sourceItemKey,
                    externalPostingId,
                    SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                    applyUrl == null ? null : SourceItemKeyFactory.canonicalizeUrl(applyUrl),
                    title,
                    description,
                    location,
                    career,
                    employmentType,
                    parseInstant(publishedAt),
                    parseInstant(expiresAt),
                    Map.of("fixture", fixturePath));
        }

        private static Instant parseInstant(String value) {
            return value == null || value.isBlank() ? null : Instant.parse(value);
        }
    }
}
