package com.jobradar.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Set;

final class WatchSubscriptionRequests {

    private WatchSubscriptionRequests() {}

    record Create(
            @Positive long companyId,
            @Size(max = 500) String location,
            @PositiveOrZero Integer careerMin,
            @PositiveOrZero Integer careerMax,
            @Size(max = 50) Set<@Size(max = 100) String> jobRoles,
            @Size(max = 50) Set<@Size(max = 100) String> skills) {}

    record UpdateFilters(
            @Size(max = 500) String location,
            @PositiveOrZero Integer careerMin,
            @PositiveOrZero Integer careerMax,
            @NotNull Boolean enabled) {}

    record Terms(@NotNull @Size(max = 50) Set<@Size(max = 100) String> values) {}
}
