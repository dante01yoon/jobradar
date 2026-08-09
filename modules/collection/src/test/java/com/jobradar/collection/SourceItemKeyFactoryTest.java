package com.jobradar.collection;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SourceItemKeyFactoryTest {

    @Test
    void externalIdHasHighestPriority() {
        String key = SourceItemKeyFactory.create(
                "job-42",
                "https://company.example/jobs/42?utm_source=newsletter",
                "https://apply.example/forms/shared",
                "Backend Engineer");

        assertThat(key).isEqualTo("external:job-42");
    }

    @Test
    void titleChangeDoesNotChangeUrlBasedKey() {
        String first = SourceItemKeyFactory.create(
                null,
                "https://company.example/jobs/42?utm_source=one",
                null,
                "Backend Engineer");
        String second = SourceItemKeyFactory.create(
                null,
                "https://company.example/jobs/42?utm_source=two",
                null,
                "Senior Backend Engineer");

        assertThat(first).isEqualTo(second).startsWith("url:");
    }
}
