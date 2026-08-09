package com.jobradar.mysql.company;

import com.jobradar.company.JobSource;
import com.jobradar.company.JobSourceRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
public class JobSourcePersistenceAdapter implements JobSourceRepository {

    private final JobSourceJpaRepository repository;
    private final ObjectMapper objectMapper;

    public JobSourcePersistenceAdapter(JobSourceJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public JobSource save(JobSource source) {
        return repository.saveAndFlush(JobSourceEntity.from(source, objectMapper)).toDomain(objectMapper);
    }

    @Override
    public Optional<JobSource> findById(long id) {
        return repository.findById(id).map(entity -> entity.toDomain(objectMapper));
    }

    @Override
    public Optional<JobSource> lockById(long id) {
        return repository.lockById(id).map(entity -> entity.toDomain(objectMapper));
    }

    @Override
    public Optional<JobSource> lockNextDue(Instant now) {
        return repository.lockNextDue(now).map(entity -> entity.toDomain(objectMapper));
    }

    @Override
    public List<JobSource> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(entity -> entity.toDomain(objectMapper))
                .toList();
    }

    @Override
    public List<JobSource> findDueSources(Instant now, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        return repository
                .findByEnabledTrueAndNextCrawlAtLessThanEqualOrderByNextCrawlAtAsc(
                        now, PageRequest.of(0, limit))
                .stream()
                .filter(source -> source.toDomain(objectMapper).isDueAt(now))
                .map(source -> source.toDomain(objectMapper))
                .toList();
    }
}
