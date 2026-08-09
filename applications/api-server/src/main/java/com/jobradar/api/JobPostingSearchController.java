package com.jobradar.api;

import com.jobradar.posting.JobPostingRepository;
import com.jobradar.search.ElasticsearchPostingService;
import com.jobradar.search.PostingSearchQuery;
import com.jobradar.search.PostingSearchResult;
import java.util.NoSuchElementException;
import java.time.Duration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;

@RestController
@RequestMapping("/api/v1/job-postings")
public class JobPostingSearchController {

    private final ElasticsearchPostingService search;
    private final JobPostingRepository postings;
    private final ApiQueryCache cache;

    public JobPostingSearchController(
            ElasticsearchPostingService search,
            JobPostingRepository postings,
            ApiQueryCache cache) {
        this.search = search;
        this.postings = postings;
        this.cache = cache;
    }

    @GetMapping
    public PostingSearchResult search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Integer careerMin,
            @RequestParam(required = false) Integer careerMax,
            @RequestParam(defaultValue = "OPEN") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PostingSearchQuery searchQuery = new PostingSearchQuery(
                query, companyId, location, careerMin, careerMax, status, page, size);
        String key = ApiQueryCache.hashedKey("search", searchQuery.toString());
        return cache.getOrLoad(
                key,
                Duration.ofMinutes(2),
                new TypeReference<>() {},
                () -> search.search(searchQuery));
    }

    @GetMapping("/{id}")
    public JobPostingView posting(@PathVariable long id) {
        return postings.findById(id)
                .map(JobPostingView::from)
                .orElseThrow(() -> new NoSuchElementException("Posting not found: " + id));
    }
}
