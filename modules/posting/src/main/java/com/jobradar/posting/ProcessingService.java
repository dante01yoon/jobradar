package com.jobradar.posting;

import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProcessingService {

    private final ProcessingIntakeService intakeService;
    private final ProcessingPageService pageService;

    public ProcessingService(
            ProcessingIntakeService intakeService, ProcessingPageService pageService) {
        this.intakeService = intakeService;
        this.pageService = pageService;
    }

    public ProcessingIntakeOutcome process(long crawlRunId, UUID sourceEventId, String owner) {
        ProcessingIntakeOutcome intake = intakeService.accept(crawlRunId, sourceEventId, owner);
        if (intake != ProcessingIntakeOutcome.READY) {
            return intake;
        }
        ProcessingPageOutcome page;
        do {
            page = pageService.processNextPage(crawlRunId, owner);
        } while (page == ProcessingPageOutcome.PAGE_PROCESSED);
        return page == ProcessingPageOutcome.STALE
                ? ProcessingIntakeOutcome.STALE
                : ProcessingIntakeOutcome.READY;
    }
}
