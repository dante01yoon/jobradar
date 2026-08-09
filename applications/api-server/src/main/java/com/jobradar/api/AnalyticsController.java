package com.jobradar.api;

import com.jobradar.analytics.AnalyticsQueryService;
import com.jobradar.analytics.CareerLevelCount;
import com.jobradar.analytics.CompanyTrendPoint;
import com.jobradar.analytics.RegionCount;
import com.jobradar.analytics.SkillCount;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsQueryService analytics;

    public AnalyticsController(AnalyticsQueryService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/skills/top")
    public List<SkillCount> topSkills(@RequestParam(defaultValue = "10") int limit) {
        return analytics.topSkills(limit);
    }

    @GetMapping("/career-levels")
    public List<CareerLevelCount> careerLevels() {
        return analytics.careerLevels();
    }

    @GetMapping("/companies/{companyId}/trend")
    public List<CompanyTrendPoint> companyTrend(
            @PathVariable long companyId,
            @RequestParam(defaultValue = "30") int days) {
        return analytics.companyTrend(companyId, days);
    }

    @GetMapping("/regions")
    public List<RegionCount> regions(@RequestParam(defaultValue = "20") int limit) {
        return analytics.regions(limit);
    }
}
