package com.jobradar.mysql.company;

import com.jobradar.company.Company;
import com.jobradar.company.CompanyRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
public class CompanyPersistenceAdapter implements CompanyRepository {

    private final CompanyJpaRepository repository;

    public CompanyPersistenceAdapter(CompanyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Company save(Company company) {
        return repository.saveAndFlush(CompanyEntity.from(company)).toDomain();
    }

    @Override
    public Optional<Company> findById(long id) {
        return repository.findById(id).map(CompanyEntity::toDomain);
    }

    @Override
    public Optional<Company> findByNormalizedName(String normalizedName) {
        return repository.findByNormalizedName(normalizedName).map(CompanyEntity::toDomain);
    }

    @Override
    public List<Company> findAll() {
        return repository.findAll(Sort.by("name")).stream().map(CompanyEntity::toDomain).toList();
    }
}
