package com.jobradar.api;

import com.jobradar.company.Company;
import java.time.Instant;

public record CompanyView(long id, String name, Instant createdAt) {

    static CompanyView from(Company company) {
        return new CompanyView(company.id(), company.name(), company.createdAt());
    }
}
