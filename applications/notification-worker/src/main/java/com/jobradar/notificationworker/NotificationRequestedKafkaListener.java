package com.jobradar.notificationworker;

import com.jobradar.kafka.EventEnvelopeJsonCodec;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationRequestedKafkaListener {

    private final EventEnvelopeJsonCodec codec;
    private final NotificationDeliveryCoordinator coordinator;

    public NotificationRequestedKafkaListener(
            EventEnvelopeJsonCodec codec, NotificationDeliveryCoordinator coordinator) {
        this.codec = codec;
        this.coordinator = coordinator;
    }

    @KafkaListener(
            topics = "${jobradar.kafka.topics.notification-requested:notification.requested.v1}",
            groupId = "${jobradar.kafka.consumer.sender.group-id:jobradar-notification-sender}")
    public void consume(String value) {
        coordinator.deliver(codec.decode(value));
    }
}
