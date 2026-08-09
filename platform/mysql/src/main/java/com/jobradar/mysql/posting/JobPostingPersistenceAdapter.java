package com.jobradar.mysql.posting;

import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
public class JobPostingPersistenceAdapter implements JobPostingRepository {

    private final JobPostingJpaRepository repository;

    public JobPostingPersistenceAdapter(JobPostingJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public JobPosting save(JobPosting posting) {
        return repository.saveAndFlush(JobPostingEntity.from(posting)).toDomain();
    }

    @Override
    public Optional<JobPosting> findById(long id) {
        return repository.findById(id).map(JobPostingEntity::toDomain);
    }

    @Override
    public List<JobPosting> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(JobPostingEntity::toDomain)
                .toList();
    }
}
