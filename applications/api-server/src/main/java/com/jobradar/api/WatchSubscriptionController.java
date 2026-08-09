package com.jobradar.api;

import com.jobradar.company.CompanyRepository;
import com.jobradar.subscription.WatchSubscriptionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class WatchSubscriptionController {

    private final WatchSubscriptionService subscriptions;
    private final CompanyRepository companies;

    public WatchSubscriptionController(
            WatchSubscriptionService subscriptions, CompanyRepository companies) {
        this.subscriptions = subscriptions;
        this.companies = companies;
    }

    @GetMapping("/companies")
    public List<CompanyView> companies() {
        return companies.findAll().stream().map(CompanyView::from).toList();
    }

    @PostMapping("/watch-subscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public WatchSubscriptionView create(
            Authentication authentication,
            @Valid @RequestBody WatchSubscriptionRequests.Create request) {
        return WatchSubscriptionView.from(subscriptions.create(
                userId(authentication),
                request.companyId(),
                request.location(),
                request.careerMin(),
                request.careerMax(),
                request.jobRoles(),
                request.skills()));
    }

    @GetMapping("/watch-subscriptions")
    public List<WatchSubscriptionView> list(Authentication authentication) {
        return subscriptions.findAll(userId(authentication)).stream()
                .map(WatchSubscriptionView::from)
                .toList();
    }

    @PatchMapping("/watch-subscriptions/{id}")
    public WatchSubscriptionView update(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody WatchSubscriptionRequests.UpdateFilters request) {
        return WatchSubscriptionView.from(subscriptions.updateFilters(
                userId(authentication),
                id,
                request.location(),
                request.careerMin(),
                request.careerMax(),
                request.enabled()));
    }

    @PutMapping("/watch-subscriptions/{id}/job-roles")
    public WatchSubscriptionView replaceJobRoles(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody WatchSubscriptionRequests.Terms request) {
        return WatchSubscriptionView.from(
                subscriptions.replaceJobRoles(userId(authentication), id, request.values()));
    }

    @PutMapping("/watch-subscriptions/{id}/skills")
    public WatchSubscriptionView replaceSkills(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody WatchSubscriptionRequests.Terms request) {
        return WatchSubscriptionView.from(
                subscriptions.replaceSkills(userId(authentication), id, request.values()));
    }

    @DeleteMapping("/watch-subscriptions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable long id) {
        subscriptions.delete(userId(authentication), id);
    }

    private static long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new IllegalStateException("Authenticated user id is unavailable");
        }
        return userId;
    }
}
