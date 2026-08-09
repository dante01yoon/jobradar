package com.jobradar.search;

import java.util.List;

public record PostingSearchResult(long total, int page, int size, List<PostingSearchHit> items) {
    public PostingSearchResult {
        items = List.copyOf(items);
    }
}
