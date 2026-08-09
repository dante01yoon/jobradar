package com.jobradar.company;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobSourceService {

    private final CompanyRepository companyRepository;
    private final JobSourceRepository sourceRepository;
    private final Clock clock;

    public JobSourceService(
            CompanyRepository companyRepository,
            JobSourceRepository sourceRepository,
            Clock clock) {
        this.companyRepository = companyRepository;
        this.sourceRepository = sourceRepository;
        this.clock = clock;
    }

    @Transactional
    public JobSource create(
            long companyId,
            SourceType sourceType,
            String externalCompanyKey,
            Map<String, Object> configuration,
            Duration crawlInterval) {
        companyRepository
                .findById(companyId)
                .orElseThrow(() -> new NoSuchElementException("Company not found: " + companyId));
        return sourceRepository.save(JobSource.create(
                companyId,
                sourceType,
                externalCompanyKey,
                configuration,
                crawlInterval,
                clock.instant()));
    }
}
