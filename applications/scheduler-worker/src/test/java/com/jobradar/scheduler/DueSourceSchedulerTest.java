package com.jobradar.scheduler;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jobradar.scheduling.CrawlRequestService;
import com.jobradar.scheduling.CrawlRun;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DueSourceSchedulerTest {

    @Test
    void drainsDueSourcesUntilRepositoryIsEmpty() {
        CrawlRequestService service = mock(CrawlRequestService.class);
        when(service.requestNextDue("scheduler-1"))
                .thenReturn(Optional.of(mock(CrawlRun.class)), Optional.empty());
        DueSourceScheduler scheduler = new DueSourceScheduler(service, "scheduler-1", 10);

        scheduler.scheduleDueSources();

        verify(service, times(2)).requestNextDue("scheduler-1");
    }
}
