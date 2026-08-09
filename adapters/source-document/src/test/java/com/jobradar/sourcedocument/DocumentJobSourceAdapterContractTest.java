package com.jobradar.sourcedocument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.CollectionFailureException;
import com.jobradar.collection.CollectionRequest;
import com.jobradar.collection.CollectionResult;
import com.jobradar.collection.JobSourceAdapter;
import com.jobradar.company.SourceType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DocumentJobSourceAdapterContractTest {

    @Test
    void rssFixtureProducesTheCommonCollectedPostingContract() {
        RssFixtureJobSourceAdapter adapter = new RssFixtureJobSourceAdapter();

        CollectionResult result = adapter.collect(request("fixtures/saramin-jobs.xml"));

        assertContract(adapter, result, SourceType.RSS, 2);
        assertThat(result.postings().getFirst().description()).doesNotContain("<p>");
        assertThat(result.postings().getFirst().sourceUrl()).doesNotContain("utm_source");
    }

    @Test
    void htmlFixturesForWantedAndJobKoreaProduceTheSameContract() {
        HtmlFixtureJobSourceAdapter adapter = new HtmlFixtureJobSourceAdapter();

        CollectionResult wanted = adapter.collect(request("fixtures/wanted-jobs.html"));
        CollectionResult jobKorea = adapter.collect(request("fixtures/jobkorea-jobs.html"));

        assertContract(adapter, wanted, SourceType.HTML, 2);
        assertContract(adapter, jobKorea, SourceType.HTML, 1);
        assertThat(wanted.postings().getFirst().sourceItemKey()).isEqualTo("external:wanted-2001");
    }

    @Test
    void rssParserRejectsDoctypeAndExternalEntities() {
        RssFixtureJobSourceAdapter adapter = new RssFixtureJobSourceAdapter();

        assertThatThrownBy(() -> adapter.collect(request("fixtures/unsafe-rss.xml")))
                .isInstanceOfSatisfying(CollectionFailureException.class, failure -> {
                    assertThat(failure.code()).isEqualTo("RSS_FIXTURE_INVALID");
                    assertThat(failure.retryable()).isFalse();
                });
    }

    @Test
    void fixturePathCannotEscapeTheFixtureDirectory() {
        assertThatThrownBy(() -> new HtmlFixtureJobSourceAdapter()
                        .collect(request("fixtures/../secrets.html")))
                .isInstanceOfSatisfying(CollectionFailureException.class, failure ->
                        assertThat(failure.code()).isEqualTo("HTML_FIXTURE_PATH_INVALID"));
    }

    private static void assertContract(
            JobSourceAdapter adapter,
            CollectionResult result,
            SourceType expectedType,
            int expectedSize) {
        assertThat(adapter.supports()).isEqualTo(expectedType);
        assertThat(result.adapterVersion()).isNotBlank();
        assertThat(result.postings()).hasSize(expectedSize).allSatisfy(posting -> {
            assertRequired(posting);
            assertThat(posting.rawPayload()).containsKeys("fixture", "format");
        });
    }

    private static void assertRequired(CollectedPosting posting) {
        assertThat(posting.sourceItemKey()).isNotBlank();
        assertThat(posting.sourceUrl()).startsWith("https://");
        assertThat(posting.applyUrl()).startsWith("https://");
        assertThat(posting.title()).isNotBlank();
        assertThat(posting.description()).isNotBlank();
    }

    private static CollectionRequest request(String fixture) {
        return new CollectionRequest(
                1L,
                1L,
                1L,
                UUID.randomUUID(),
                Map.of("fixture", fixture));
    }
}
