package com.jobradar.scheduling;

public final class JobSourceNotFoundException extends RuntimeException {

    public JobSourceNotFoundException(long jobSourceId) {
        super("Job source not found: " + jobSourceId);
    }
}
