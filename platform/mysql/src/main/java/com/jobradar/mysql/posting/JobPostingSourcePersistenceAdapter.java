package com.jobradar.mysql.posting;

import com.jobradar.posting.JobPostingSource;
import com.jobradar.posting.JobPostingSourceRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
public class JobPostingSourcePersistenceAdapter implements JobPostingSourceRepository {

    private final JobPostingSourceJpaRepository repository;

    public JobPostingSourcePersistenceAdapter(JobPostingSourceJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public JobPostingSource save(JobPostingSource source) {
        return repository.saveAndFlush(JobPostingSourceEntity.from(source)).toDomain();
    }

    @Override
    public Optional<JobPostingSource> findByJobSourceIdAndSourceItemKey(
            long jobSourceId, String sourceItemKey) {
        return repository
                .findByJobSourceIdAndSourceItemKey(jobSourceId, sourceItemKey)
                .map(JobPostingSourceEntity::toDomain);
    }

    @Override
    public Optional<JobPostingSource> findByJobSourceIdAndExternalPostingId(
            long jobSourceId, String externalPostingId) {
        if (externalPostingId == null || externalPostingId.isBlank()) {
            return Optional.empty();
        }
        return repository
                .findByJobSourceIdAndExternalPostingId(jobSourceId, externalPostingId)
                .map(JobPostingSourceEntity::toDomain);
    }

    @Override
    public Optional<JobPostingSource> findByCompanyIdAndIdentityFingerprint(
            long companyId, String identityFingerprint) {
        return repository
                .findFirstByCompanyAndIdentity(companyId, identityFingerprint)
                .map(JobPostingSourceEntity::toDomain);
    }

    @Override
    public List<JobPostingSource> findByJobPostingId(long jobPostingId) {
        return repository.findByJobPostingIdOrderById(jobPostingId).stream()
                .map(JobPostingSourceEntity::toDomain)
                .toList();
    }

    @Override
    public List<JobPostingSource> findMissingCandidates(long jobSourceId, long generation) {
        return repository.findMissingCandidates(jobSourceId, generation).stream()
                .map(JobPostingSourceEntity::toDomain)
                .toList();
    }

    @Override
    public List<JobPostingSource> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(JobPostingSourceEntity::toDomain)
                .toList();
    }
}
