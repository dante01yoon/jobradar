package com.jobradar.analytics;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsQueryService {

    private final AnalyticsRepository analytics;
    private final Clock clock;

    public AnalyticsQueryService(AnalyticsRepository analytics, Clock clock) {
        this.analytics = analytics;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SkillCount> topSkills(int limit) {
        requireLimit(limit);
        return analytics.topSkills(limit);
    }

    @Transactional(readOnly = true)
    public List<CareerLevelCount> careerLevels() {
        return analytics.careerLevels();
    }

    @Transactional(readOnly = true)
    public List<CompanyTrendPoint> companyTrend(long companyId, int days) {
        if (companyId < 1 || days < 1 || days > 365) {
            throw new IllegalArgumentException("Company trend parameters are invalid");
        }
        return analytics.companyTrend(companyId, clock.instant().minus(Duration.ofDays(days)));
    }

    @Transactional(readOnly = true)
    public List<RegionCount> regions(int limit) {
        requireLimit(limit);
        return analytics.regions(limit);
    }

    private static void requireLimit(int limit) {
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("Analytics limit must be between 1 and 100");
        }
    }
}
