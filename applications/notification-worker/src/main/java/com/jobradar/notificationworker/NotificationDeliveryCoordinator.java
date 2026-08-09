package com.jobradar.notificationworker;

import com.jobradar.identity.SecretCipher;
import com.jobradar.notification.DeliveryAttemptResult;
import com.jobradar.notification.DeliveryPreparationService;
import com.jobradar.notification.DeliveryResultService;
import com.jobradar.notification.NotificationChannelRepository;
import com.jobradar.notification.NotificationChannelStatus;
import com.jobradar.notification.NotificationDelivery;
import com.jobradar.notification.NotificationDeliveryRepository;
import com.jobradar.notification.NotificationDeliveryStatus;
import com.jobradar.notification.NotificationMessage;
import com.jobradar.notification.NotificationMessageProvider;
import com.jobradar.notification.UserJobAlertRepository;
import com.jobradar.outbox.EventEnvelope;
import java.time.Clock;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class NotificationDeliveryCoordinator {

    private final DeliveryPreparationService preparation;
    private final DeliveryResultService results;
    private final NotificationDeliveryRepository deliveries;
    private final NotificationChannelRepository channels;
    private final UserJobAlertRepository alerts;
    private final SecretCipher cipher;
    private final Map<com.jobradar.notification.NotificationChannelType, NotificationMessageProvider>
            providers;
    private final Clock clock;
    private final Duration retryClaimLease;

    public NotificationDeliveryCoordinator(
            DeliveryPreparationService preparation,
            DeliveryResultService results,
            NotificationDeliveryRepository deliveries,
            NotificationChannelRepository channels,
            UserJobAlertRepository alerts,
            SecretCipher cipher,
            List<NotificationMessageProvider> providers,
            Clock clock,
            @Value("${jobradar.notification.retry-claim-lease:PT2M}") Duration retryClaimLease) {
        this.preparation = preparation;
        this.results = results;
        this.deliveries = deliveries;
        this.channels = channels;
        this.alerts = alerts;
        this.cipher = cipher;
        this.providers = new EnumMap<>(com.jobradar.notification.NotificationChannelType.class);
        providers.forEach(provider -> this.providers.put(provider.supports(), provider));
        this.clock = clock;
        if (retryClaimLease.isNegative() || retryClaimLease.isZero()) {
            throw new IllegalArgumentException("Retry claim lease must be positive");
        }
        this.retryClaimLease = retryClaimLease;
    }

    public void deliver(EventEnvelope event) {
        preparation.prepare(event).forEach(this::attempt);
    }

    public void retryDue(int limit) {
        deliveries
                .claimRetryable(clock.instant(), limit, retryClaimLease, UUID.randomUUID())
                .forEach(this::attempt);
    }

    private void attempt(NotificationDelivery delivery) {
        if (delivery.status() != NotificationDeliveryStatus.PENDING
                && delivery.status() != NotificationDeliveryStatus.RETRY_WAIT) {
            return;
        }
        var channel = channels.findById(delivery.channelId()).orElseThrow();
        if (channel.status() != NotificationChannelStatus.ACTIVE) {
            results.record(
                    delivery.id(), DeliveryAttemptResult.permanent("CHANNEL_DISABLED"));
            return;
        }
        var alert = alerts.findById(delivery.userJobAlertId()).orElseThrow();
        var provider = providers.get(channel.type());
        if (provider == null) {
            results.record(
                    delivery.id(), DeliveryAttemptResult.permanent("PROVIDER_NOT_CONFIGURED"));
            return;
        }
        String destination = cipher.decrypt(channel.encryptedDestination()).value();
        String title = "JobRadar: " + alert.title();
        String body = alert.eventType() + " · status=" + alert.postingStatus()
                + " · postingId=" + alert.jobPostingId();
        DeliveryAttemptResult result = provider.send(new NotificationMessage(
                delivery.id(), channel.type(), destination, title, body));
        results.record(delivery.id(), result);
    }
}
