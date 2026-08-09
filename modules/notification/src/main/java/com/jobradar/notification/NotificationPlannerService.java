package com.jobradar.notification;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxRepository;
import com.jobradar.outbox.ProcessedEventRepository;
import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import com.jobradar.subscription.PostingCandidate;
import com.jobradar.subscription.WatchSubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPlannerService {

    private static final String CONSUMER = "notification-planner";
    private static final Set<String> SUPPORTED_EVENTS = Set.of(
            "posting.created.v1", "posting.closed.v1", "posting.reopened.v1");

    private final ProcessedEventRepository processedEvents;
    private final JobPostingRepository postings;
    private final WatchSubscriptionRepository subscriptions;
    private final UserJobAlertRepository alerts;
    private final NotificationScheduleRepository schedules;
    private final OutboxRepository outbox;
    private final Clock clock;

    public NotificationPlannerService(
            ProcessedEventRepository processedEvents,
            JobPostingRepository postings,
            WatchSubscriptionRepository subscriptions,
            UserJobAlertRepository alerts,
            NotificationScheduleRepository schedules,
            OutboxRepository outbox,
            Clock clock) {
        this.processedEvents = processedEvents;
        this.postings = postings;
        this.subscriptions = subscriptions;
        this.alerts = alerts;
        this.schedules = schedules;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public NotificationPlanningOutcome plan(EventEnvelope event) {
        if (!SUPPORTED_EVENTS.contains(event.eventType())) {
            throw new IllegalArgumentException("Unsupported notification event: " + event.eventType());
        }
        Instant now = clock.instant();
        if (!processedEvents.recordIfAbsent(CONSUMER, event.eventId(), now)) {
            return NotificationPlanningOutcome.duplicate();
        }
        long postingId = payloadLong(event, "postingId");
        JobPosting posting = postings.findById(postingId).orElseThrow();
        long payloadVersion = payloadLong(event, "postingVersion");
        if (payloadVersion != event.aggregateVersion() || payloadVersion > posting.postingVersion()) {
            throw new IllegalArgumentException("Posting event version is inconsistent");
        }
        PostingCandidate candidate = new PostingCandidate(
                posting.companyId(),
                posting.title(),
                posting.description(),
                posting.location(),
                posting.careerMin(),
                posting.careerMax());
        int created = 0;
        for (var subscription : subscriptions.findEnabledByCompanyId(posting.companyId())) {
            if (!subscription.matches(candidate)) {
                continue;
            }
            UserJobAlert proposed = UserJobAlert.create(
                    subscription.userId(),
                    posting.id(),
                    event.eventId(),
                    event.eventType(),
                    payloadVersion,
                    posting.title(),
                    payloadText(event, "status"),
                    now);
            var inserted = alerts.createIfAbsent(proposed);
            if (inserted.isEmpty()) {
                continue;
            }
            created++;
            UserJobAlert alert = inserted.get();
            NotificationCadence cadence = schedules
                    .findByUserId(alert.userId())
                    .map(NotificationSchedule::cadence)
                    .orElse(NotificationCadence.NONE);
            if (cadence == NotificationCadence.IMMEDIATE) {
                outbox.append(requestedEvent(alert, event, now), now);
            }
        }
        return new NotificationPlanningOutcome(false, created);
    }

    private static EventEnvelope requestedEvent(
            UserJobAlert alert, EventEnvelope source, Instant now) {
        return new EventEnvelope(
                UUID.randomUUID(),
                "notification.requested.v1",
                1,
                now,
                source.correlationId(),
                "UserJobAlert",
                alert.id(),
                1,
                Map.of(
                        "userJobAlertId", alert.id(),
                        "userId", alert.userId(),
                        "sourceEventId", source.eventId().toString(),
                        "cadence", NotificationCadence.IMMEDIATE.name()));
    }

    private static long payloadLong(EventEnvelope event, String key) {
        Object value = event.payload().get(key);
        if (value instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        throw new IllegalArgumentException("Event payload requires positive " + key);
    }

    private static String payloadText(EventEnvelope event, String key) {
        Object value = event.payload().get(key);
        if (value instanceof String text && !text.isBlank()) {
            return text;
        }
        throw new IllegalArgumentException("Event payload requires " + key);
    }
}
