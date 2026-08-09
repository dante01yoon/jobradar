package com.jobradar.analytics;

public record AnalyticsProjectionOutcome(boolean duplicateEvent, boolean currentStateChanged) {

    public static AnalyticsProjectionOutcome duplicate() {
        return new AnalyticsProjectionOutcome(true, false);
    }
}
