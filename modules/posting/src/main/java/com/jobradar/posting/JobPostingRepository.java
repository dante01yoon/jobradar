package com.jobradar.posting;

import java.util.List;
import java.util.Optional;

public interface JobPostingRepository {

    JobPosting save(JobPosting posting);

    Optional<JobPosting> findById(long id);

    List<JobPosting> findAll();
}
