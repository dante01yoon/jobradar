package com.jobradar.mysql.subscription;

import com.jobradar.subscription.WatchSubscription;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "watch_subscriptions")
class WatchSubscriptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "company_id", nullable = false)
    private long companyId;

    @Column(name = "location_filter", length = 500)
    private String locationFilter;

    @Column(name = "career_min")
    private Integer careerMin;

    @Column(name = "career_max")
    private Integer careerMax;

    @Column(nullable = false)
    private boolean enabled;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "watch_job_roles",
            joinColumns = @JoinColumn(name = "watch_subscription_id"))
    @Column(name = "role_name", nullable = false, length = 100)
    private Set<String> jobRoles = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "watch_skills",
            joinColumns = @JoinColumn(name = "watch_subscription_id"))
    @Column(name = "skill_name", nullable = false, length = 100)
    private Set<String> skills = new HashSet<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected WatchSubscriptionEntity() {}

    static WatchSubscriptionEntity from(WatchSubscription subscription) {
        WatchSubscriptionEntity entity = new WatchSubscriptionEntity();
        entity.id = subscription.id();
        entity.userId = subscription.userId();
        entity.companyId = subscription.companyId();
        entity.locationFilter = subscription.locationFilter();
        entity.careerMin = subscription.careerMin();
        entity.careerMax = subscription.careerMax();
        entity.enabled = subscription.enabled();
        entity.jobRoles = new HashSet<>(subscription.jobRoles());
        entity.skills = new HashSet<>(subscription.skills());
        entity.createdAt = subscription.createdAt();
        entity.updatedAt = subscription.updatedAt();
        entity.version = subscription.version();
        return entity;
    }

    WatchSubscription toDomain() {
        return new WatchSubscription(
                id,
                userId,
                companyId,
                locationFilter,
                careerMin,
                careerMax,
                enabled,
                jobRoles,
                skills,
                createdAt,
                updatedAt,
                version);
    }
}
