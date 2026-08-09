package com.jobradar.api;

import com.jobradar.posting.JobPostingRepository;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/postings")
public class PostingApiController {

    private final JobPostingRepository repository;

    public PostingApiController(JobPostingRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<JobPostingView> postings(
            @RequestParam(defaultValue = "0") long afterId,
            @RequestParam(defaultValue = "100") int size) {
        return repository.findPageAfterId(afterId, size).stream()
                .map(JobPostingView::from)
                .toList();
    }

    @GetMapping("/{postingId}")
    public JobPostingView posting(@PathVariable long postingId) {
        return repository
                .findById(postingId)
                .map(JobPostingView::from)
                .orElseThrow(() -> new NoSuchElementException("Posting not found: " + postingId));
    }
}
