package com.jobradar.company;

import java.time.Instant;
import java.util.Objects;

public record Company(Long id, String name, String normalizedName, Instant createdAt, long version) {

    public Company {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Company id must be positive");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Company name must not be blank");
        }
        if (normalizedName == null || normalizedName.isBlank()) {
            throw new IllegalArgumentException("Normalized company name must not be blank");
        }
        Objects.requireNonNull(createdAt, "createdAt");
        if (version < 0) {
            throw new IllegalArgumentException("Company version must not be negative");
        }
    }

    public static Company create(String name, Instant now) {
        Objects.requireNonNull(now, "now");
        String displayName = name == null ? null : name.trim().replaceAll("\\s+", " ");
        return new Company(null, displayName, CompanyNameNormalizer.normalize(name), now, 0);
    }
}
