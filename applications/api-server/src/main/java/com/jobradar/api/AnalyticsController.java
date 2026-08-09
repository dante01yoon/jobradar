package com.jobradar.api;

import com.jobradar.analytics.AnalyticsQueryService;
import com.jobradar.analytics.CareerLevelCount;
import com.jobradar.analytics.CompanyTrendPoint;
import com.jobradar.analytics.RegionCount;
import com.jobradar.analytics.SkillCount;
import java.util.List;
import java.time.Duration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsQueryService analytics;
    private final ApiQueryCache cache;

    public AnalyticsController(AnalyticsQueryService analytics, ApiQueryCache cache) {
        this.analytics = analytics;
        this.cache = cache;
    }

    @GetMapping("/skills/top")
    public List<SkillCount> topSkills(@RequestParam(defaultValue = "10") int limit) {
        return cache.getOrLoad(
                "analytics:skills:" + limit,
                Duration.ofHours(1),
                new TypeReference<>() {},
                () -> analytics.topSkills(limit));
    }

    @GetMapping("/career-levels")
    public List<CareerLevelCount> careerLevels() {
        return cache.getOrLoad(
                "analytics:career-levels",
                Duration.ofHours(1),
                new TypeReference<>() {},
                analytics::careerLevels);
    }

    @GetMapping("/companies/{companyId}/trend")
    public List<CompanyTrendPoint> companyTrend(
            @PathVariable long companyId,
            @RequestParam(defaultValue = "30") int days) {
        return cache.getOrLoad(
                "analytics:company-trend:" + companyId + ":" + days,
                Duration.ofMinutes(15),
                new TypeReference<>() {},
                () -> analytics.companyTrend(companyId, days));
    }

    @GetMapping("/regions")
    public List<RegionCount> regions(@RequestParam(defaultValue = "20") int limit) {
        return cache.getOrLoad(
                "analytics:regions:" + limit,
                Duration.ofHours(1),
                new TypeReference<>() {},
                () -> analytics.regions(limit));
    }
}
