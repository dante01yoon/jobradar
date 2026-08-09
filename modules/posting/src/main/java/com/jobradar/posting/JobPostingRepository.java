package com.jobradar.posting;

import java.util.List;
import java.util.Optional;

public interface JobPostingRepository {

    JobPosting save(JobPosting posting);

    Optional<JobPosting> findById(long id);

    List<JobPosting> findAll();

    default List<JobPosting> findPageAfterId(long afterId, int limit) {
        if (afterId < 0 || limit <= 0 || limit > 10_000) {
            throw new IllegalArgumentException("Posting page cursor or size is invalid");
        }
        return findAll().stream()
                .filter(posting -> posting.id() > afterId)
                .sorted(java.util.Comparator.comparingLong(JobPosting::id))
                .limit(limit)
                .toList();
    }
}
