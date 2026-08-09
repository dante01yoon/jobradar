package com.jobradar.notification;

import java.util.Optional;

public interface NotificationScheduleRepository {

    NotificationSchedule save(NotificationSchedule schedule);

    Optional<NotificationSchedule> findByUserId(long userId);
}
