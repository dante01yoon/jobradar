package com.jobradar.subscription;

import java.util.List;
import java.util.Optional;

public interface WatchSubscriptionRepository {

    WatchSubscription save(WatchSubscription subscription);

    Optional<WatchSubscription> findByIdAndUserId(long id, long userId);

    List<WatchSubscription> findByUserId(long userId);

    List<WatchSubscription> findEnabledByCompanyId(long companyId);

    void delete(long id, long userId);
}
