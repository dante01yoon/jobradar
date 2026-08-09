package com.jobradar.api;

import com.jobradar.subscription.WatchSubscription;
import java.time.Instant;
import java.util.Set;

public record WatchSubscriptionView(
        long id,
        long companyId,
        String location,
        Integer careerMin,
        Integer careerMax,
        boolean enabled,
        Set<String> jobRoles,
        Set<String> skills,
        Instant createdAt,
        Instant updatedAt) {

    static WatchSubscriptionView from(WatchSubscription subscription) {
        return new WatchSubscriptionView(
                subscription.id(),
                subscription.companyId(),
                subscription.locationFilter(),
                subscription.careerMin(),
                subscription.careerMax(),
                subscription.enabled(),
                subscription.jobRoles(),
                subscription.skills(),
                subscription.createdAt(),
                subscription.updatedAt());
    }
}
