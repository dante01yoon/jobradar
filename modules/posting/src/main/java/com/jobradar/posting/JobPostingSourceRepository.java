package com.jobradar.posting;

import java.util.List;
import java.util.Optional;

public interface JobPostingSourceRepository {

    JobPostingSource save(JobPostingSource source);

    Optional<JobPostingSource> findByJobSourceIdAndSourceItemKey(
            long jobSourceId, String sourceItemKey);

    Optional<JobPostingSource> findByJobSourceIdAndExternalPostingId(
            long jobSourceId, String externalPostingId);

    Optional<JobPostingSource> findByCompanyIdAndIdentityFingerprint(
            long companyId, String identityFingerprint);

    List<JobPostingSource> findByJobPostingId(long jobPostingId);

    List<JobPostingSource> findMissingCandidates(long jobSourceId, long generation);

    List<JobPostingSource> findAll();
}
