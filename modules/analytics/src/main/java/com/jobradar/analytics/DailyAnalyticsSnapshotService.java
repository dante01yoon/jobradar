package com.jobradar.analytics;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailyAnalyticsSnapshotService {

    private final AnalyticsRepository analytics;
    private final Clock clock;

    public DailyAnalyticsSnapshotService(AnalyticsRepository analytics, Clock clock) {
        this.analytics = analytics;
        this.clock = clock;
    }

    @Transactional
    public void refresh() {
        analytics.refreshDailySkillStats(
                LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC), clock.instant());
    }
}
