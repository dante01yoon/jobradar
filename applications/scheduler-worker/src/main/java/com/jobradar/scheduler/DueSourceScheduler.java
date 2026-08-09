package com.jobradar.scheduler;

import com.jobradar.scheduling.CrawlRequestService;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DueSourceScheduler {

    private final CrawlRequestService crawlRequestService;
    private final String schedulerId;
    private final int batchSize;

    public DueSourceScheduler(
            CrawlRequestService crawlRequestService,
            @Value("${jobradar.scheduler.instance-id:${HOSTNAME:local-scheduler}}") String schedulerId,
            @Value("${jobradar.scheduler.batch-size:20}") int batchSize) {
        if (batchSize < 1) {
            throw new IllegalArgumentException("Scheduler batch size must be positive");
        }
        this.crawlRequestService = crawlRequestService;
        this.schedulerId = schedulerId;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${jobradar.scheduler.poll-interval:PT10S}")
    public void scheduleDueSources() {
        for (int index = 0; index < batchSize; index++) {
            Optional<?> requested = crawlRequestService.requestNextDue(schedulerId);
            if (requested.isEmpty()) {
                return;
            }
        }
    }
}
