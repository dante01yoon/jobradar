package com.jobradar.api;

import com.jobradar.notification.NotificationCadence;
import com.jobradar.notification.NotificationChannel;
import com.jobradar.notification.NotificationChannelService;
import com.jobradar.notification.NotificationChannelType;
import com.jobradar.notification.NotificationInboxService;
import com.jobradar.notification.NotificationSchedule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
    private final NotificationChannelService channels;

    public NotificationController(
            NotificationInboxService inbox, NotificationChannelService channels) {
        this.inbox = inbox;
        this.channels = channels;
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

    @org.springframework.web.bind.annotation.PostMapping("/notification-channels/email")
    public ChannelView registerEmail(Authentication authentication) {
        return ChannelView.from(channels.registerEmail(userId(authentication)));
    }

    @org.springframework.web.bind.annotation.PostMapping("/notification-channels/discord")
    public ChannelView registerDiscord(
            Authentication authentication,
            @Valid @RequestBody DiscordChannelRequest request) {
        return ChannelView.from(
                channels.registerDiscord(userId(authentication), request.webhookUrl()));
    }

    record ScheduleRequest(@NotNull NotificationCadence cadence) {}

    record ScheduleView(NotificationCadence cadence, Instant updatedAt) {
        static ScheduleView from(NotificationSchedule schedule) {
            return new ScheduleView(schedule.cadence(), schedule.updatedAt());
        }
    }

    record ReadAllResponse(int updatedCount) {}

    record DiscordChannelRequest(@NotBlank @Size(max = 2000) String webhookUrl) {}

    record ChannelView(long id, NotificationChannelType type, String destination, String status) {
        static ChannelView from(NotificationChannel channel) {
            return new ChannelView(
                    channel.id(),
                    channel.type(),
                    channel.maskedDestination(),
                    channel.status().name());
        }
    }

    private static long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new IllegalStateException("Authenticated user id is unavailable");
        }
        return userId;
    }
}
