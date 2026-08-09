package com.jobradar.company;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyService {

    private final CompanyRepository repository;
    private final Clock clock;

    public CompanyService(CompanyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Company create(String name) {
        Company company = Company.create(name, clock.instant());
        repository.findByNormalizedName(company.normalizedName()).ifPresent(existing -> {
            throw new DuplicateCompanyException(company.normalizedName());
        });
        return repository.save(company);
    }

    @Transactional(readOnly = true)
    public List<Company> findAll() {
        return repository.findAll();
    }
}
