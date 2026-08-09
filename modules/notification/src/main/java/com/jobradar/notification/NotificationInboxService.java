package com.jobradar.notification;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationInboxService {

    private final UserJobAlertRepository alerts;
    private final NotificationScheduleRepository schedules;
    private final Clock clock;

    public NotificationInboxService(
            UserJobAlertRepository alerts, NotificationScheduleRepository schedules, Clock clock) {
        this.alerts = alerts;
        this.schedules = schedules;
        this.clock = clock;
    }

    public List<UserJobAlert> alerts(long userId) {
        return alerts.findByUserId(userId);
    }

    @Transactional
    public UserJobAlert markRead(long userId, long alertId) {
        UserJobAlert alert = alerts
                .findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new NoSuchElementException("Alert not found: " + alertId));
        return alerts.save(alert.markRead(clock.instant()));
    }

    @Transactional
    public int markAllRead(long userId) {
        return alerts.markAllRead(userId, clock.instant());
    }

    @Transactional
    public NotificationSchedule changeSchedule(long userId, NotificationCadence cadence) {
        NotificationSchedule schedule = schedules
                .findByUserId(userId)
                .map(current -> current.change(cadence, clock.instant()))
                .orElseGet(() -> NotificationSchedule.create(userId, cadence, clock.instant()));
        return schedules.save(schedule);
    }
}
