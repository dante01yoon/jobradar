package com.jobradar.notification;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DigestPreparationService {

    private final NotificationDigestRepository digests;
    private final Clock clock;

    public DigestPreparationService(NotificationDigestRepository digests, Clock clock) {
        this.digests = digests;
        this.clock = clock;
    }

    @Transactional
    public List<NotificationDelivery> prepareDue(int limit, int maximumItemsPerDigest) {
        if (limit < 1 || limit > 500
                || maximumItemsPerDigest < 1
                || maximumItemsPerDigest > 500) {
            throw new IllegalArgumentException("Digest limits are invalid");
        }
        return digests.createDue(clock.instant(), limit, maximumItemsPerDigest);
    }
}
