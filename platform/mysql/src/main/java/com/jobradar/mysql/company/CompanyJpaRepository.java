package com.jobradar.mysql.company;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface CompanyJpaRepository extends JpaRepository<CompanyEntity, Long> {

    Optional<CompanyEntity> findByNormalizedName(String normalizedName);
}
