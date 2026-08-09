package com.jobradar.api;

import com.jobradar.notification.UserJobAlert;
import java.time.Instant;
import java.util.UUID;

public record UserJobAlertView(
        long id,
        long jobPostingId,
        UUID sourceEventId,
        String eventType,
        long postingVersion,
        String title,
        String postingStatus,
        Instant readAt,
        Instant createdAt) {

    static UserJobAlertView from(UserJobAlert alert) {
        return new UserJobAlertView(
                alert.id(),
                alert.jobPostingId(),
                alert.sourceEventId(),
                alert.eventType(),
                alert.postingVersion(),
                alert.title(),
                alert.postingStatus(),
                alert.readAt(),
                alert.createdAt());
    }
}
