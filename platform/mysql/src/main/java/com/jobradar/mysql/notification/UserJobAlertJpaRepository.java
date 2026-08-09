package com.jobradar.mysql.notification;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserJobAlertJpaRepository extends JpaRepository<UserJobAlertEntity, Long> {

    Optional<UserJobAlertEntity> findByUserIdAndSourceEventId(long userId, String sourceEventId);

    Optional<UserJobAlertEntity> findByIdAndUserId(long id, long userId);

    List<UserJobAlertEntity> findByUserIdOrderByCreatedAtDescIdDesc(long userId);
}
