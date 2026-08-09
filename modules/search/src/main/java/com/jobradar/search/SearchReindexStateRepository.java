package com.jobradar.search;

import java.time.Instant;
import java.util.Optional;

public interface SearchReindexStateRepository {

    Optional<String> activeTarget();

    String beginOrResume(String proposedTarget, Instant now);

    void complete(String target, Instant now);
}
