package com.jobradar.collection;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record CollectionRequest(
        long crawlRunId,
        long jobSourceId,
        long crawlGeneration,
        UUID correlationId,
        Map<String, Object> sourceConfiguration) {

    public CollectionRequest {
        if (crawlRunId < 1 || jobSourceId < 1 || crawlGeneration < 1) {
            throw new IllegalArgumentException("Run, source, and generation ids must be positive");
        }
        Objects.requireNonNull(correlationId, "correlationId");
        sourceConfiguration = Map.copyOf(Objects.requireNonNull(sourceConfiguration, "sourceConfiguration"));
    }
}
