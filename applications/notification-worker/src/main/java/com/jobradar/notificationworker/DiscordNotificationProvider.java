package com.jobradar.notificationworker;

import com.jobradar.notification.DeliveryAttemptResult;
import com.jobradar.notification.DiscordWebhookValidator;
import com.jobradar.notification.NotificationChannelType;
import com.jobradar.notification.NotificationMessage;
import com.jobradar.notification.NotificationMessageProvider;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class DiscordNotificationProvider implements NotificationMessageProvider {

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final DiscordWebhookValidator validator;
    private final ObjectMapper objectMapper;

    public DiscordNotificationProvider(
            DiscordWebhookValidator validator, ObjectMapper objectMapper) {
        this.validator = validator;
        this.objectMapper = objectMapper;
    }

    @Override
    public NotificationChannelType supports() {
        return NotificationChannelType.DISCORD;
    }

    @Override
    public DeliveryAttemptResult send(NotificationMessage message) {
        URI target = validator.validate(message.destination());
        HttpRequest request = HttpRequest.newBuilder(target)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("User-Agent", "JobRadar/0.1")
                .POST(HttpRequest.BodyPublishers.ofString(payload(message)))
                .build();
        try {
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return DeliveryAttemptResult.sent(null);
            }
            if (status == 429) {
                return DeliveryAttemptResult.retryable(
                        "DISCORD_RATE_LIMITED", retryAfter(response));
            }
            if (status >= 500) {
                return DeliveryAttemptResult.retryable(
                        "DISCORD_SERVER_ERROR", Duration.ofMinutes(1));
            }
            return DeliveryAttemptResult.permanent("DISCORD_HTTP_" + status);
        } catch (HttpTimeoutException exception) {
            return DeliveryAttemptResult.unknown("DISCORD_TIMEOUT_UNKNOWN");
        } catch (IOException exception) {
            return DeliveryAttemptResult.unknown("DISCORD_IO_UNKNOWN");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return DeliveryAttemptResult.unknown("DISCORD_INTERRUPTED_UNKNOWN");
        }
    }

    private String payload(NotificationMessage message) {
        try {
            String content = "**" + message.title() + "**\n" + message.body();
            if (content.length() > 2000) {
                content = content.substring(0, 1997) + "...";
            }
            return objectMapper.writeValueAsString(Map.of("content", content));
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Discord message cannot be serialized", exception);
        }
    }

    private static Duration retryAfter(HttpResponse<?> response) {
        return response.headers()
                .firstValue("Retry-After")
                .flatMap(value -> {
                    try {
                        return java.util.Optional.of(Duration.ofSeconds(Math.max(1, Long.parseLong(value))));
                    } catch (NumberFormatException exception) {
                        return java.util.Optional.empty();
                    }
                })
                .orElse(Duration.ofMinutes(1));
    }
}
