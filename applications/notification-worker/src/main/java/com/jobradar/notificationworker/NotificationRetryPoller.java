package com.jobradar.notificationworker;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationRetryPoller {

    private final NotificationDeliveryCoordinator coordinator;

    public NotificationRetryPoller(NotificationDeliveryCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    @Scheduled(fixedDelayString = "${jobradar.notification.retry-poll-delay:30000}")
    public void retryDue() {
        coordinator.retryDue(100);
    }
}
