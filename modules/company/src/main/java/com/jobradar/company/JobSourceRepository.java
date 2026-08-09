package com.jobradar.company;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface JobSourceRepository {

    JobSource save(JobSource source);

    Optional<JobSource> findById(long id);

    Optional<JobSource> lockById(long id);

    Optional<JobSource> lockNextDue(Instant now);

    List<JobSource> findAll();

    List<JobSource> findDueSources(Instant now, int limit);
}
