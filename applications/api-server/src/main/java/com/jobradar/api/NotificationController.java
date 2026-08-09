package com.jobradar.api;

import com.jobradar.notification.NotificationCadence;
import com.jobradar.notification.NotificationInboxService;
import com.jobradar.notification.NotificationSchedule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class NotificationController {

    private final NotificationInboxService inbox;

    public NotificationController(NotificationInboxService inbox) {
        this.inbox = inbox;
    }

    @GetMapping("/alerts")
    public List<UserJobAlertView> alerts(Authentication authentication) {
        return inbox.alerts(userId(authentication)).stream().map(UserJobAlertView::from).toList();
    }

    @PatchMapping("/alerts/{id}/read")
    public UserJobAlertView markRead(Authentication authentication, @PathVariable long id) {
        return UserJobAlertView.from(inbox.markRead(userId(authentication), id));
    }

    @PatchMapping("/alerts/read-all")
    public ReadAllResponse markAllRead(Authentication authentication) {
        return new ReadAllResponse(inbox.markAllRead(userId(authentication)));
    }

    @PutMapping("/notification-schedule")
    public ScheduleView changeSchedule(
            Authentication authentication, @Valid @RequestBody ScheduleRequest request) {
        return ScheduleView.from(inbox.changeSchedule(userId(authentication), request.cadence()));
    }

    record ScheduleRequest(@NotNull NotificationCadence cadence) {}

    record ScheduleView(NotificationCadence cadence, Instant updatedAt) {
        static ScheduleView from(NotificationSchedule schedule) {
            return new ScheduleView(schedule.cadence(), schedule.updatedAt());
        }
    }

    record ReadAllResponse(int updatedCount) {}

    private static long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new IllegalStateException("Authenticated user id is unavailable");
        }
        return userId;
    }
}
