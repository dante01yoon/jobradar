package com.jobradar.posting;

import java.time.Instant;
import java.util.Map;

public interface PostingSnapshotRepository {

    boolean saveIfAbsent(
            long jobPostingId,
            long postingVersion,
            String contentHash,
            Map<String, Object> snapshot,
            Instant createdAt);
}
