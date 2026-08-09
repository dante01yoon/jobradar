package com.jobradar.notificationworker;

import com.jobradar.identity.SecretCipher;
import com.jobradar.notification.DeliveryAttemptResult;
import com.jobradar.notification.DeliveryPreparationService;
import com.jobradar.notification.DeliveryResultService;
import com.jobradar.notification.DigestPreparationService;
import com.jobradar.notification.NotificationChannelRepository;
import com.jobradar.notification.NotificationChannelStatus;
import com.jobradar.notification.NotificationDelivery;
import com.jobradar.notification.NotificationDeliveryRepository;
import com.jobradar.notification.NotificationDeliveryStatus;
import com.jobradar.notification.NotificationMessage;
import com.jobradar.notification.NotificationMessageProvider;
import com.jobradar.notification.UserJobAlert;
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
    private final DigestPreparationService digests;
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
            DigestPreparationService digests,
            NotificationDeliveryRepository deliveries,
            NotificationChannelRepository channels,
            UserJobAlertRepository alerts,
            SecretCipher cipher,
            List<NotificationMessageProvider> providers,
            Clock clock,
            @Value("${jobradar.notification.retry-claim-lease:PT2M}") Duration retryClaimLease) {
        this.preparation = preparation;
        this.results = results;
        this.digests = digests;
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
        preparation.prepare(event).forEach(this::claimAndAttempt);
    }

    public void retryDue(int limit) {
        deliveries
                .claimDue(clock.instant(), limit, retryClaimLease, UUID.randomUUID())
                .forEach(this::attempt);
    }

    public void deliverDueDigests(int limit, int maximumItemsPerDigest) {
        digests.prepareDue(limit, maximumItemsPerDigest).forEach(this::claimAndAttempt);
    }

    private void claimAndAttempt(NotificationDelivery delivery) {
        deliveries
                .claimForAttempt(
                        delivery.id(), clock.instant(), retryClaimLease, UUID.randomUUID())
                .ifPresent(this::attempt);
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
        List<UserJobAlert> deliveryAlerts = alerts.findByIds(
                deliveries.findAlertIdsByDeliveryId(delivery.id()));
        if (deliveryAlerts.isEmpty()) {
            results.record(
                    delivery.id(), DeliveryAttemptResult.permanent("DELIVERY_WITHOUT_ALERTS"));
            return;
        }
        var provider = providers.get(channel.type());
        if (provider == null) {
            results.record(
                    delivery.id(), DeliveryAttemptResult.permanent("PROVIDER_NOT_CONFIGURED"));
            return;
        }
        String destination = cipher.decrypt(channel.encryptedDestination()).value();
        String title = deliveryAlerts.size() == 1
                ? "JobRadar: " + deliveryAlerts.getFirst().title()
                : "JobRadar: " + deliveryAlerts.size() + " job updates";
        String body = messageBody(deliveryAlerts);
        DeliveryAttemptResult result = provider.send(new NotificationMessage(
                delivery.id(), channel.type(), destination, title, body));
        results.record(delivery.id(), result);
    }

    private static String messageBody(List<UserJobAlert> alerts) {
        StringBuilder body = new StringBuilder();
        int displayed = Math.min(alerts.size(), 20);
        for (int index = 0; index < displayed; index++) {
            var alert = alerts.get(index);
            if (!body.isEmpty()) {
                body.append('\n');
            }
            body.append("- ")
                    .append(alert.title())
                    .append(" · ")
                    .append(alert.postingStatus())
                    .append(" · postingId=")
                    .append(alert.jobPostingId());
        }
        if (alerts.size() > displayed) {
            body.append("\n- and ").append(alerts.size() - displayed).append(" more");
        }
        return body.toString();
    }
}
