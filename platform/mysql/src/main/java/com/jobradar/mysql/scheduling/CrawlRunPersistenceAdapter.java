package com.jobradar.mysql.scheduling;

import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class CrawlRunPersistenceAdapter implements CrawlRunRepository {

    private final CrawlRunJpaRepository repository;

    public CrawlRunPersistenceAdapter(CrawlRunJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public CrawlRun save(CrawlRun run) {
        return repository.saveAndFlush(CrawlRunEntity.from(run)).toDomain();
    }

    @Override
    public Optional<CrawlRun> findById(long id) {
        return repository.findById(id).map(CrawlRunEntity::toDomain);
    }

    @Override
    public Optional<CrawlRun> lockById(long id) {
        return repository.lockById(id).map(CrawlRunEntity::toDomain);
    }

    @Override
    public Optional<CrawlRun> findByJobSourceIdAndGeneration(long jobSourceId, long generation) {
        return repository
                .findByJobSourceIdAndGeneration(jobSourceId, generation)
                .map(CrawlRunEntity::toDomain);
    }

    @Override
    public List<CrawlRun> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(CrawlRunEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public boolean tryStartCollection(long crawlRunId, Instant now, Instant staleBefore) {
        return repository.tryStartCollection(crawlRunId, now, staleBefore) == 1;
    }

    @Override
    @Transactional
    public boolean releaseCollectionForRetry(long crawlRunId, Instant now) {
        return repository.releaseCollectionForRetry(crawlRunId, now) == 1;
    }
}
