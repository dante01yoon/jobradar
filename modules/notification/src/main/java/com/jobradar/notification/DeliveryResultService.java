package com.jobradar.notification;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryResultService {

    private final NotificationDeliveryRepository deliveries;
    private final Clock clock;
    private final int maximumAttempts;

    public DeliveryResultService(
            NotificationDeliveryRepository deliveries,
            Clock clock,
            @org.springframework.beans.factory.annotation.Value("${jobradar.notification.maximum-attempts:5}")
                    int maximumAttempts) {
        this.deliveries = deliveries;
        this.clock = clock;
        if (maximumAttempts < 1) {
            throw new IllegalArgumentException("Maximum delivery attempts must be positive");
        }
        this.maximumAttempts = maximumAttempts;
    }

    @Transactional
    public NotificationDelivery record(long deliveryId, DeliveryAttemptResult result) {
        NotificationDelivery delivery = deliveries.findById(deliveryId).orElseThrow();
        var now = clock.instant();
        NotificationDelivery updated = switch (result.kind()) {
            case SENT -> delivery.sent(result.providerMessageId(), now);
            case UNKNOWN -> delivery.unknown(result.errorCode(), now);
            case PERMANENT_FAILURE -> delivery.failed(result.errorCode(), now);
            case RETRYABLE_FAILURE -> delivery.attemptCount() + 1 >= maximumAttempts
                    ? delivery.failed("MAX_ATTEMPTS_" + result.errorCode(), now)
                    : delivery.retry(result.errorCode(), now, result.retryAfter());
        };
        NotificationDelivery saved = deliveries.save(updated);
        deliveries.updateDigestBatchStatus(saved.id(), saved.status());
        return saved;
    }
}
