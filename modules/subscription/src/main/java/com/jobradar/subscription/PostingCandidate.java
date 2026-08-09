package com.jobradar.subscription;

public record PostingCandidate(
        long companyId,
        String title,
        String description,
        String location,
        Integer careerMin,
        Integer careerMax) {}
