package com.jobradar.mysql.subscription;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface WatchSubscriptionJpaRepository
        extends JpaRepository<WatchSubscriptionEntity, Long> {

    Optional<WatchSubscriptionEntity> findByIdAndUserId(long id, long userId);

    List<WatchSubscriptionEntity> findByUserIdOrderById(long userId);

    List<WatchSubscriptionEntity> findByCompanyIdAndEnabledTrueOrderById(long companyId);

    long deleteByIdAndUserId(long id, long userId);
}
