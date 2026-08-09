package com.jobradar.notification;

import java.time.Instant;
import java.util.Objects;

public record NotificationSchedule(
        Long id,
        long userId,
        NotificationCadence cadence,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public NotificationSchedule {
        if (id != null && id < 1 || userId < 1) {
            throw new IllegalArgumentException("Notification schedule ids must be positive");
        }
        Objects.requireNonNull(cadence, "cadence");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) {
            throw new IllegalArgumentException("Schedule version must not be negative");
        }
    }

    public static NotificationSchedule create(
            long userId, NotificationCadence cadence, Instant now) {
        return new NotificationSchedule(null, userId, cadence, now, now, 0);
    }

    public NotificationSchedule change(NotificationCadence cadence, Instant now) {
        return new NotificationSchedule(id, userId, cadence, createdAt, now, version);
    }
}
