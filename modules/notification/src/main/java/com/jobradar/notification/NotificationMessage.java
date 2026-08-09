package com.jobradar.notification;

public record NotificationMessage(
        long deliveryId,
        NotificationChannelType channelType,
        String destination,
        String title,
        String body) {}
