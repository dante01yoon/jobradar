package com.jobradar.notification;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.ProcessedEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryPreparationService {

    private static final String CONSUMER = "notification-sender";

    private final ProcessedEventRepository processedEvents;
    private final UserJobAlertRepository alerts;
    private final NotificationChannelRepository channels;
    private final NotificationDeliveryRepository deliveries;
    private final Clock clock;

    public DeliveryPreparationService(
            ProcessedEventRepository processedEvents,
            UserJobAlertRepository alerts,
            NotificationChannelRepository channels,
            NotificationDeliveryRepository deliveries,
            Clock clock) {
        this.processedEvents = processedEvents;
        this.alerts = alerts;
        this.channels = channels;
        this.deliveries = deliveries;
        this.clock = clock;
    }

    @Transactional
    public List<NotificationDelivery> prepare(EventEnvelope event) {
        if (!"notification.requested.v1".equals(event.eventType())) {
            throw new IllegalArgumentException("Expected notification.requested.v1");
        }
        Instant now = clock.instant();
        if (!processedEvents.recordIfAbsent(CONSUMER, event.eventId(), now)) {
            return List.of();
        }
        long alertId = payloadLong(event, "userJobAlertId");
        long userId = payloadLong(event, "userId");
        UserJobAlert alert = alerts.findById(alertId)
                .filter(candidate -> candidate.userId() == userId)
                .orElseThrow();
        return channels.findActiveByUserId(userId).stream()
                .map(channel -> deliveries.createIfAbsent(
                        NotificationDelivery.pending(userId, alert.id(), channel.id(), now)))
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    private static long payloadLong(EventEnvelope event, String key) {
        Object value = event.payload().get(key);
        if (value instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        throw new IllegalArgumentException("Event payload requires positive " + key);
    }
}
