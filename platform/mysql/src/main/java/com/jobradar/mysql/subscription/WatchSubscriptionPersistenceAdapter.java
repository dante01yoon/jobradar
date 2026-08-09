package com.jobradar.mysql.subscription;

import com.jobradar.subscription.WatchSubscription;
import com.jobradar.subscription.WatchSubscriptionRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class WatchSubscriptionPersistenceAdapter implements WatchSubscriptionRepository {

    private final WatchSubscriptionJpaRepository repository;

    public WatchSubscriptionPersistenceAdapter(WatchSubscriptionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public WatchSubscription save(WatchSubscription subscription) {
        return repository.saveAndFlush(WatchSubscriptionEntity.from(subscription)).toDomain();
    }

    @Override
    public Optional<WatchSubscription> findByIdAndUserId(long id, long userId) {
        return repository.findByIdAndUserId(id, userId).map(WatchSubscriptionEntity::toDomain);
    }

    @Override
    public List<WatchSubscription> findByUserId(long userId) {
        return repository.findByUserIdOrderById(userId).stream()
                .map(WatchSubscriptionEntity::toDomain)
                .toList();
    }

    @Override
    public List<WatchSubscription> findEnabledByCompanyId(long companyId) {
        return repository.findByCompanyIdAndEnabledTrueOrderById(companyId).stream()
                .map(WatchSubscriptionEntity::toDomain)
                .toList();
    }

    @Override
    public void delete(long id, long userId) {
        repository.deleteByIdAndUserId(id, userId);
    }
}
