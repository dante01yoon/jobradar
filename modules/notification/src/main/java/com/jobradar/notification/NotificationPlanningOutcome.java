package com.jobradar.notification;

public record NotificationPlanningOutcome(boolean duplicateEvent, int alertsCreated) {

    public static NotificationPlanningOutcome duplicate() {
        return new NotificationPlanningOutcome(true, 0);
    }
}
