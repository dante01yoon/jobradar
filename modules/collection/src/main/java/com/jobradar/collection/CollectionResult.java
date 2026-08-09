package com.jobradar.collection;

import com.jobradar.scheduling.CrawlResult;
import java.util.List;
import java.util.Objects;

public record CollectionResult(
        CrawlResult result, List<CollectedPosting> postings, String adapterVersion) {

    public CollectionResult {
        Objects.requireNonNull(result, "result");
        postings = List.copyOf(Objects.requireNonNull(postings, "postings"));
        if (adapterVersion == null || adapterVersion.isBlank()) {
            throw new IllegalArgumentException("Adapter version must not be blank");
        }
    }
}
