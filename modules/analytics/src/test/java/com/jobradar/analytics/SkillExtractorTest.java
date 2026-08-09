package com.jobradar.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SkillExtractorTest {

    private final SkillExtractor extractor = new SkillExtractor();

    @Test
    void extractsCanonicalAliasesWithoutMatchingGoInsideWords() {
        assertThat(extractor.extract(
                        "SpringBoot Engineer",
                        "Build services with K8s, Postgres, Golang and JavaScript"))
                .containsExactlyInAnyOrder(
                        "Spring Boot", "Kubernetes", "PostgreSQL", "Go", "JavaScript")
                .doesNotContain("Java");
    }
}
