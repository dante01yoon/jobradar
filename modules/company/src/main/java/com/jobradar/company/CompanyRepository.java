package com.jobradar.company;

import java.util.List;
import java.util.Optional;

public interface CompanyRepository {

    Company save(Company company);

    Optional<Company> findById(long id);

    Optional<Company> findByNormalizedName(String normalizedName);

    List<Company> findAll();
}
