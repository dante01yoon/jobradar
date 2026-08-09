package com.jobradar.search;

public record PostingSearchQuery(
        String text,
        Long companyId,
        String location,
        Integer careerMin,
        Integer careerMax,
        String status,
        int page,
        int size) {

    public PostingSearchQuery {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Search page or size is invalid");
        }
        if (companyId != null && companyId < 1) {
            throw new IllegalArgumentException("Company id must be positive");
        }
        if (careerMin != null && careerMin < 0 || careerMax != null && careerMax < 0) {
            throw new IllegalArgumentException("Career filters must not be negative");
        }
    }
}
