package com.jobradar.api;

import com.jobradar.collection.CollectedPostingStagingRepository;
import com.jobradar.company.CompanyRepository;
import com.jobradar.company.CompanyService;
import com.jobradar.company.JobSourceRepository;
import com.jobradar.company.JobSourceService;
import com.jobradar.scheduling.CrawlRequestService;
import com.jobradar.scheduling.CrawlRun;
import com.jobradar.scheduling.CrawlRunRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminApiController {

    private final CompanyService companyService;
    private final CompanyRepository companyRepository;
    private final JobSourceService jobSourceService;
    private final JobSourceRepository jobSourceRepository;
    private final CrawlRequestService crawlRequestService;
    private final CrawlRunRepository crawlRunRepository;
    private final CollectedPostingStagingRepository stagingRepository;

    public AdminApiController(
            CompanyService companyService,
            CompanyRepository companyRepository,
            JobSourceService jobSourceService,
            JobSourceRepository jobSourceRepository,
            CrawlRequestService crawlRequestService,
            CrawlRunRepository crawlRunRepository,
            CollectedPostingStagingRepository stagingRepository) {
        this.companyService = companyService;
        this.companyRepository = companyRepository;
        this.jobSourceService = jobSourceService;
        this.jobSourceRepository = jobSourceRepository;
        this.crawlRequestService = crawlRequestService;
        this.crawlRunRepository = crawlRunRepository;
        this.stagingRepository = stagingRepository;
    }

    @PostMapping("/companies")
    @ResponseStatus(HttpStatus.CREATED)
    public CompanyView createCompany(@Valid @RequestBody CreateCompanyRequest request) {
        return CompanyView.from(companyService.create(request.name()));
    }

    @GetMapping("/companies")
    public List<CompanyView> companies() {
        return companyRepository.findAll().stream().map(CompanyView::from).toList();
    }

    @PostMapping("/job-sources")
    @ResponseStatus(HttpStatus.CREATED)
    public JobSourceView createJobSource(@Valid @RequestBody CreateJobSourceRequest request) {
        return JobSourceView.from(jobSourceService.create(
                request.companyId(),
                request.sourceType(),
                request.externalCompanyKey(),
                request.configuration(),
                Duration.ofSeconds(request.crawlIntervalSeconds())));
    }

    @GetMapping("/job-sources")
    public List<JobSourceView> jobSources() {
        return jobSourceRepository.findAll().stream().map(JobSourceView::from).toList();
    }

    @PostMapping("/job-sources/{sourceId}/crawl")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CrawlRunView requestCrawl(
            @PathVariable long sourceId, HttpServletRequest servletRequest) {
        UUID correlationId = (UUID) servletRequest.getAttribute(CorrelationIdFilter.ATTRIBUTE);
        CrawlRun run = crawlRequestService.requestNow(sourceId, "admin-api", correlationId);
        return CrawlRunView.from(run, 0);
    }

    @GetMapping("/crawl-runs")
    public List<CrawlRunView> crawlRuns() {
        return crawlRunRepository.findAll().stream()
                .map(run -> CrawlRunView.from(
                        run, stagingRepository.countByCrawlRunId(run.id())))
                .toList();
    }

    @GetMapping("/crawl-runs/{crawlRunId}")
    public CrawlRunView crawlRun(@PathVariable long crawlRunId) {
        CrawlRun run = crawlRunRepository
                .findById(crawlRunId)
                .orElseThrow(() -> new NoSuchElementException("Crawl run not found: " + crawlRunId));
        return CrawlRunView.from(run, stagingRepository.countByCrawlRunId(run.id()));
    }
}
