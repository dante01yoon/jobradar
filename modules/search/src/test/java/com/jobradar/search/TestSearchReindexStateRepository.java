package com.jobradar.search;

import java.time.Instant;
import java.util.Optional;

final class TestSearchReindexStateRepository implements SearchReindexStateRepository {

    private String target;

    @Override
    public Optional<String> activeTarget() {
        return Optional.ofNullable(target);
    }

    @Override
    public String beginOrResume(String proposedTarget, Instant now) {
        if (target == null) {
            target = proposedTarget;
        }
        return target;
    }

    @Override
    public void complete(String target, Instant now) {
        if (!target.equals(this.target)) {
            throw new IllegalStateException("Unexpected test reindex target");
        }
        this.target = null;
    }
}
