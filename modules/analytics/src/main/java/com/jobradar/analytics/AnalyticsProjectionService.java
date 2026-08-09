package com.jobradar.analytics;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.ProcessedEventRepository;
import com.jobradar.posting.JobPosting;
import com.jobradar.posting.JobPostingRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsProjectionService {

    private static final String CONSUMER = "analytics-projector";
    private static final Set<String> SUPPORTED_EVENTS = Set.of(
            "posting.created.v1",
            "posting.updated.v1",
            "posting.closed.v1",
            "posting.reopened.v1");

    private final ProcessedEventRepository processedEvents;
    private final JobPostingRepository postings;
    private final AnalyticsRepository analytics;
    private final SkillExtractor skillExtractor;
    private final Clock clock;

    public AnalyticsProjectionService(
            ProcessedEventRepository processedEvents,
            JobPostingRepository postings,
            AnalyticsRepository analytics,
            SkillExtractor skillExtractor,
            Clock clock) {
        this.processedEvents = processedEvents;
        this.postings = postings;
        this.analytics = analytics;
        this.skillExtractor = skillExtractor;
        this.clock = clock;
    }

    @Transactional
    public AnalyticsProjectionOutcome project(EventEnvelope event) {
        if (!SUPPORTED_EVENTS.contains(event.eventType())) {
            throw new IllegalArgumentException("Unsupported analytics event: " + event.eventType());
        }
        Instant now = clock.instant();
        if (!processedEvents.recordIfAbsent(CONSUMER, event.eventId(), now)) {
            return AnalyticsProjectionOutcome.duplicate();
        }
        long postingId = payloadLong(event, "postingId");
        long payloadVersion = payloadLong(event, "postingVersion");
        JobPosting posting = postings.findById(postingId).orElseThrow();
        if (payloadVersion != event.aggregateVersion() || payloadVersion > posting.postingVersion()) {
            throw new IllegalArgumentException("Posting event version is inconsistent");
        }
        Set<String> skills = skillExtractor.extract(posting.title(), posting.description());
        boolean changed = analytics.project(event, posting, skills, now);
        return new AnalyticsProjectionOutcome(false, changed);
    }

    private static long payloadLong(EventEnvelope event, String key) {
        Object value = event.payload().get(key);
        if (value instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        throw new IllegalArgumentException("Event payload requires positive " + key);
    }
}
