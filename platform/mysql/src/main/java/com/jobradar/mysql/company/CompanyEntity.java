package com.jobradar.mysql.company;

import com.jobradar.company.Company;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "companies")
class CompanyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 200, unique = true)
    private String normalizedName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected CompanyEntity() {}

    private CompanyEntity(Company company) {
        this.id = company.id();
        this.name = company.name();
        this.normalizedName = company.normalizedName();
        this.createdAt = company.createdAt();
        this.version = company.version();
    }

    static CompanyEntity from(Company company) {
        return new CompanyEntity(company);
    }

    Company toDomain() {
        return new Company(id, name, normalizedName, createdAt, version);
    }
}
