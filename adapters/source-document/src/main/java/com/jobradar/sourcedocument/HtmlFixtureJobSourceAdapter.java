package com.jobradar.sourcedocument;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectionFailureException;
import com.jobradar.collection.CollectionRequest;
import com.jobradar.collection.CollectionResult;
import com.jobradar.collection.JobSourceAdapter;
import com.jobradar.collection.SourceItemKeyFactory;
import com.jobradar.company.SourceType;
import com.jobradar.scheduling.CrawlResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

@Component
public class HtmlFixtureJobSourceAdapter implements JobSourceAdapter {

    @Override
    public SourceType supports() {
        return SourceType.HTML;
    }

    @Override
    public CollectionResult collect(CollectionRequest request) {
        try (FixtureResourcePolicy.Resource resource = FixtureResourcePolicy.open(
                request.sourceConfiguration().get("fixture"), ".html", "HTML")) {
            Document document = Jsoup.parse(
                    resource.input(), StandardCharsets.UTF_8.name(), "https://fixtures.jobradar.local/");
            List<CollectedPosting> postings = new ArrayList<>();
            for (Element element : document.select("article.job")) {
                postings.add(toPosting(element, resource.path()));
            }
            if (postings.isEmpty()) {
                throw new IllegalArgumentException("HTML fixture has no article.job elements");
            }
            return new CollectionResult(
                    CrawlResult.FULL_SUCCESS,
                    List.copyOf(postings),
                    "html-fixture:1.0.0");
        } catch (IOException | IllegalArgumentException exception) {
            throw new CollectionFailureException(
                    "HTML_FIXTURE_INVALID",
                    "HTML fixture is invalid",
                    false,
                    exception);
        }
    }

    private static CollectedPosting toPosting(Element element, String fixture) {
        Element link = requiredElement(element.selectFirst("a.job-link"), "HTML job link");
        String sourceUrl = required(link.absUrl("href"), "HTML job link");
        String externalId = nullable(element.attr("data-external-id"));
        String title = required(text(element, ".title"), "HTML title");
        String description = required(text(element, ".description"), "HTML description");
        return new CollectedPosting(
                SourceItemKeyFactory.create(externalId, sourceUrl, sourceUrl, title),
                externalId,
                SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                title,
                description,
                nullable(text(element, ".location")),
                nullable(element.attr("data-career")),
                nullable(element.attr("data-employment-type")),
                parseInstant(element.attr("data-published-at")),
                parseInstant(element.attr("data-expires-at")),
                Map.of("fixture", fixture, "format", "HTML"));
    }

    private static String text(Element element, String selector) {
        Element selected = element.selectFirst(selector);
        return selected == null ? null : selected.text();
    }

    private static Element requiredElement(Element value, String label) {
        if (value == null) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    private static String nullable(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static Instant parseInstant(String value) {
        return value == null || value.isBlank() ? null : Instant.parse(value);
    }
}
