package com.jobradar.company;

import java.util.Locale;

public final class CompanyNameNormalizer {

    private CompanyNameNormalizer() {}

    public static String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Company name must not be blank");
        }
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
