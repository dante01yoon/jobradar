package com.jobradar.fixture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jobradar.collection.CollectionFailureException;
import com.jobradar.collection.CollectionRequest;
import com.jobradar.collection.CollectionResult;
import com.jobradar.company.SourceType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class FixtureJobSourceAdapterTest {

    private final FixtureJobSourceAdapter adapter = new FixtureJobSourceAdapter(JsonMapper.builder().build());

    @Test
    void readsFixtureIntoCommonCollectionContract() {
        CollectionResult result = adapter.collect(new CollectionRequest(
                10L,
                7L,
                3L,
                UUID.randomUUID(),
                Map.of("fixture", "fixtures/openai-jobs.json")));

        assertThat(adapter.supports()).isEqualTo(SourceType.FIXTURE);
        assertThat(result.adapterVersion()).isEqualTo("fixture:1.0.0");
        assertThat(result.postings())
                .hasSize(2)
                .allSatisfy(posting -> {
                    assertThat(posting.sourceItemKey()).isNotBlank();
                    assertThat(posting.title()).isNotBlank();
                    assertThat(posting.sourceUrl()).startsWith("https://");
                });
    }

    @Test
    void classifiesMissingFixtureAsPermanentFailure() {
        CollectionRequest request = new CollectionRequest(
                10L,
                7L,
                3L,
                UUID.randomUUID(),
                Map.of("fixture", "fixtures/missing.json"));

        assertThatThrownBy(() -> adapter.collect(request))
                .isInstanceOf(CollectionFailureException.class)
                .satisfies(exception -> assertThat(((CollectionFailureException) exception).retryable())
                        .isFalse());
    }

    @Test
    void acceptsAnEmptySuccessfulCollection() {
        CollectionResult result = collect("fixtures/empty-jobs.json");

        assertThat(result.result().name()).isEqualTo("FULL_SUCCESS");
        assertThat(result.postings()).isEmpty();
    }

    @Test
    void removesDuplicateSourceItemKeysDeterministically() {
        CollectionResult result = collect("fixtures/duplicate-jobs.json");

        assertThat(result.postings())
                .singleElement()
                .satisfies(posting -> {
                    assertThat(posting.sourceItemKey()).isEqualTo("external:duplicate-1");
                    assertThat(posting.title()).isEqualTo("Backend Engineer");
                });
    }

    @Test
    void classifiesInvalidFixtureAsPermanentFailure() {
        assertThatThrownBy(() -> collect("fixtures/invalid-jobs.json"))
                .isInstanceOf(CollectionFailureException.class)
                .satisfies(exception -> {
                    CollectionFailureException failure = (CollectionFailureException) exception;
                    assertThat(failure.code()).isEqualTo("FIXTURE_INVALID");
                    assertThat(failure.retryable()).isFalse();
                });
    }

    private CollectionResult collect(String fixture) {
        return adapter.collect(new CollectionRequest(
                10L, 7L, 3L, UUID.randomUUID(), Map.of("fixture", fixture)));
    }
}
