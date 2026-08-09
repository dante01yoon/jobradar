package com.jobradar.company;

public final class DuplicateCompanyException extends RuntimeException {

    public DuplicateCompanyException(String normalizedName) {
        super("Company already exists: " + normalizedName);
    }
}
