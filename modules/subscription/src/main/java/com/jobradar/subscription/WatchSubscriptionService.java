package com.jobradar.subscription;

import com.jobradar.company.CompanyRepository;
import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WatchSubscriptionService {

    private final WatchSubscriptionRepository subscriptions;
    private final CompanyRepository companies;
    private final Clock clock;

    public WatchSubscriptionService(
            WatchSubscriptionRepository subscriptions, CompanyRepository companies, Clock clock) {
        this.subscriptions = subscriptions;
        this.companies = companies;
        this.clock = clock;
    }

    @Transactional
    public WatchSubscription create(
            long userId,
            long companyId,
            String location,
            Integer careerMin,
            Integer careerMax,
            Set<String> jobRoles,
            Set<String> skills) {
        companies.findById(companyId)
                .orElseThrow(() -> new NoSuchElementException("Company not found: " + companyId));
        return subscriptions.save(WatchSubscription.create(
                userId,
                companyId,
                location,
                careerMin,
                careerMax,
                jobRoles,
                skills,
                clock.instant()));
    }

    public List<WatchSubscription> findAll(long userId) {
        return subscriptions.findByUserId(userId);
    }

    @Transactional
    public WatchSubscription updateFilters(
            long userId,
            long id,
            String location,
            Integer careerMin,
            Integer careerMax,
            boolean enabled) {
        WatchSubscription current = required(userId, id);
        return subscriptions.save(current.updateFilters(
                location, careerMin, careerMax, enabled, clock.instant()));
    }

    @Transactional
    public WatchSubscription replaceJobRoles(long userId, long id, Set<String> roles) {
        return subscriptions.save(required(userId, id).replaceJobRoles(roles, clock.instant()));
    }

    @Transactional
    public WatchSubscription replaceSkills(long userId, long id, Set<String> skills) {
        return subscriptions.save(required(userId, id).replaceSkills(skills, clock.instant()));
    }

    @Transactional
    public void delete(long userId, long id) {
        required(userId, id);
        subscriptions.delete(id, userId);
    }

    private WatchSubscription required(long userId, long id) {
        return subscriptions
                .findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NoSuchElementException("Watch subscription not found: " + id));
    }
}
