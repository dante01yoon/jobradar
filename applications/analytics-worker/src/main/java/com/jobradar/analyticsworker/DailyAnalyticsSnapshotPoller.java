package com.jobradar.analyticsworker;

import com.jobradar.analytics.DailyAnalyticsSnapshotService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DailyAnalyticsSnapshotPoller {

    private final DailyAnalyticsSnapshotService snapshots;

    public DailyAnalyticsSnapshotPoller(DailyAnalyticsSnapshotService snapshots) {
        this.snapshots = snapshots;
    }

    @Scheduled(cron = "${jobradar.analytics.snapshot-cron:0 5 * * * *}", zone = "UTC")
    public void refresh() {
        snapshots.refresh();
    }
}
