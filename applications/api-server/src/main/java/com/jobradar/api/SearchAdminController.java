package com.jobradar.api;

import com.jobradar.search.ElasticsearchPostingService;
import com.jobradar.search.SearchReindexResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/search")
public class SearchAdminController {

    private final ElasticsearchPostingService search;

    public SearchAdminController(ElasticsearchPostingService search) {
        this.search = search;
    }

    @PostMapping("/reindex")
    public SearchReindexResult reindex() {
        return search.reindex();
    }
}
