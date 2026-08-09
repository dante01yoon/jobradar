package com.jobradar.notification;

public interface NotificationMessageProvider {

    NotificationChannelType supports();

    DeliveryAttemptResult send(NotificationMessage message);
}
