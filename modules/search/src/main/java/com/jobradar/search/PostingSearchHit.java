package com.jobradar.search;

import java.time.Instant;

public record PostingSearchHit(
        long id,
        long companyId,
        String title,
        String description,
        String location,
        Integer careerMin,
        Integer careerMax,
        String employmentType,
        Instant publishedAt,
        Instant expiresAt,
        String status,
        long postingVersion,
        double score) {}
