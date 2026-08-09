package com.jobradar.notification;

import java.time.Instant;
import java.util.List;

public interface NotificationDigestRepository {

    List<NotificationDelivery> createDue(Instant now, int limit, int maximumItemsPerDigest);
}
