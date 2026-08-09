package com.jobradar.analytics;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.posting.JobPosting;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface AnalyticsRepository {

    boolean project(
            EventEnvelope event, JobPosting posting, Set<String> skills, Instant projectedAt);

    void refreshDailySkillStats(LocalDate date, Instant computedAt);

    List<SkillCount> topSkills(int limit);

    List<CareerLevelCount> careerLevels();

    List<CompanyTrendPoint> companyTrend(long companyId, Instant from);

    List<RegionCount> regions(int limit);
}
