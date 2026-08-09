package com.jobradar.notification;

import java.util.List;
import java.util.Optional;

public interface UserJobAlertRepository {

    Optional<UserJobAlert> createIfAbsent(UserJobAlert alert);

    UserJobAlert save(UserJobAlert alert);

    Optional<UserJobAlert> findById(long id);

    Optional<UserJobAlert> findByIdAndUserId(long id, long userId);

    List<UserJobAlert> findByUserId(long userId);

    List<UserJobAlert> findByIds(List<Long> ids);

    int markAllRead(long userId, java.time.Instant now);
}
