package com.jobradar.mysql.scheduling;

import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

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
    public Optional<CrawlRun> findByJobSourceIdAndGeneration(long jobSourceId, long generation) {
        return repository
                .findByJobSourceIdAndGeneration(jobSourceId, generation)
                .map(CrawlRunEntity::toDomain);
    }
}
