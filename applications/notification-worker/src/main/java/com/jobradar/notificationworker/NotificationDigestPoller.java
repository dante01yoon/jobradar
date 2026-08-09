package com.jobradar.notificationworker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationDigestPoller {

    private final NotificationDeliveryCoordinator coordinator;
    private final int batchSize;
    private final int maximumItems;

    public NotificationDigestPoller(
            NotificationDeliveryCoordinator coordinator,
            @Value("${jobradar.notification.digest-batch-size:100}") int batchSize,
            @Value("${jobradar.notification.digest-maximum-items:100}") int maximumItems) {
        this.coordinator = coordinator;
        this.batchSize = batchSize;
        this.maximumItems = maximumItems;
    }

    @Scheduled(cron = "${jobradar.notification.digest-cron:10 * * * * *}", zone = "UTC")
    public void deliverDue() {
        coordinator.deliverDueDigests(batchSize, maximumItems);
    }
}
