package com.jobradar.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class CompanyNameNormalizerTest {

    @Test
    void trimsCollapsesWhitespaceAndLowercases() {
        assertThat(CompanyNameNormalizer.normalize("  OpenAI   Korea  "))
                .isEqualTo("openai korea");
    }

    @Test
    void rejectsBlankName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CompanyNameNormalizer.normalize("   "));
    }
}
