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
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

@Component
public class RssFixtureJobSourceAdapter implements JobSourceAdapter {

    @Override
    public SourceType supports() {
        return SourceType.RSS;
    }

    @Override
    public CollectionResult collect(CollectionRequest request) {
        try (FixtureResourcePolicy.Resource resource = FixtureResourcePolicy.open(
                request.sourceConfiguration().get("fixture"), ".xml", "RSS")) {
            List<CollectedPosting> postings = parse(resource);
            return new CollectionResult(
                    CrawlResult.FULL_SUCCESS,
                    postings,
                    "rss-fixture:1.0.0");
        } catch (XMLStreamException | IOException | IllegalArgumentException exception) {
            throw new CollectionFailureException(
                    "RSS_FIXTURE_INVALID",
                    "RSS fixture is invalid",
                    false,
                    exception);
        }
    }

    private static List<CollectedPosting> parse(FixtureResourcePolicy.Resource resource)
            throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
        XMLStreamReader reader = factory.createXMLStreamReader(resource.input());
        List<CollectedPosting> postings = new ArrayList<>();
        Map<String, String> item = null;
        try {
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String name = reader.getLocalName().toLowerCase(Locale.ROOT);
                    if ("item".equals(name) || "entry".equals(name)) {
                        item = new LinkedHashMap<>();
                    } else if (item != null && isSupportedField(name)) {
                        String value = "link".equals(name) && reader.getAttributeValue(null, "href") != null
                                ? reader.getAttributeValue(null, "href")
                                : reader.getElementText();
                        if (value != null && !value.isBlank()) {
                            item.putIfAbsent(name, value.trim());
                        }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && item != null) {
                    String name = reader.getLocalName().toLowerCase(Locale.ROOT);
                    if ("item".equals(name) || "entry".equals(name)) {
                        postings.add(toPosting(item, resource.path()));
                        item = null;
                    }
                }
            }
            return List.copyOf(postings);
        } finally {
            reader.close();
        }
    }

    private static boolean isSupportedField(String name) {
        return switch (name) {
            case "guid", "id", "link", "title", "description", "summary", "content",
                    "location", "career", "employmenttype", "pubdate", "published", "updated",
                    "expires" -> true;
            default -> false;
        };
    }

    private static CollectedPosting toPosting(Map<String, String> item, String fixture) {
        String externalId = first(item, "guid", "id");
        String sourceUrl = required(first(item, "link"), "RSS link");
        String title = required(first(item, "title"), "RSS title");
        String description = required(
                Jsoup.parse(first(item, "description", "summary", "content", "title")).text(),
                "RSS description");
        return new CollectedPosting(
                SourceItemKeyFactory.create(externalId, sourceUrl, sourceUrl, title),
                externalId,
                SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                SourceItemKeyFactory.canonicalizeUrl(sourceUrl),
                title,
                description,
                first(item, "location"),
                first(item, "career"),
                first(item, "employmenttype"),
                parseInstant(first(item, "pubdate", "published", "updated")),
                parseInstant(first(item, "expires")),
                Map.of("fixture", fixture, "format", "RSS"));
    }

    private static String first(Map<String, String> values, String... names) {
        for (String name : names) {
            String value = values.get(name);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String required(String value, String label) {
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
        } catch (DateTimeParseException first) {
            try {
                return OffsetDateTime.parse(value).toInstant();
            } catch (DateTimeParseException second) {
                return ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            }
        }
    }
}
