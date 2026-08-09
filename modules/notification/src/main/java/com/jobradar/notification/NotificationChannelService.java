package com.jobradar.notification;

import com.jobradar.identity.SecretCipher;
import com.jobradar.identity.SecretValue;
import com.jobradar.identity.UserAccountRepository;
import java.net.URI;
import java.time.Clock;
import java.util.NoSuchElementException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "jobradar.identity.enabled", havingValue = "true")
public class NotificationChannelService {

    private final NotificationChannelRepository channels;
    private final UserAccountRepository users;
    private final SecretCipher cipher;
    private final DiscordWebhookValidator discordValidator;
    private final Clock clock;
    private final int keyVersion;

    public NotificationChannelService(
            NotificationChannelRepository channels,
            UserAccountRepository users,
            SecretCipher cipher,
            DiscordWebhookValidator discordValidator,
            Clock clock,
            @Value("${jobradar.identity.encryption-key-version:1}") int keyVersion) {
        this.channels = channels;
        this.users = users;
        this.cipher = cipher;
        this.discordValidator = discordValidator;
        this.clock = clock;
        if (keyVersion < 1) {
            throw new IllegalArgumentException("Encryption key version must be positive");
        }
        this.keyVersion = keyVersion;
    }

    @Transactional
    public NotificationChannel registerEmail(long userId) {
        String email = users.findById(userId)
                .filter(user -> user.canLogin())
                .orElseThrow(() -> new NoSuchElementException("Active user not found: " + userId))
                .email();
        return upsert(userId, NotificationChannelType.EMAIL, email, maskEmail(email));
    }

    @Transactional
    public NotificationChannel registerDiscord(long userId, String webhookUrl) {
        URI uri = discordValidator.validate(webhookUrl);
        return upsert(
                userId,
                NotificationChannelType.DISCORD,
                uri.toASCIIString(),
                uri.getHost() + "/api/webhooks/***/***");
    }

    private NotificationChannel upsert(
            long userId,
            NotificationChannelType type,
            String destination,
            String maskedDestination) {
        var current = channels.findByUserIdAndType(userId, type);
        NotificationChannel replacement = NotificationChannel.active(
                userId,
                type,
                cipher.encrypt(new SecretValue(destination)),
                maskedDestination,
                keyVersion,
                clock.instant());
        if (current.isPresent()) {
            NotificationChannel old = current.get();
            replacement = new NotificationChannel(
                    old.id(),
                    userId,
                    type,
                    replacement.encryptedDestination(),
                    maskedDestination,
                    keyVersion,
                    NotificationChannelStatus.ACTIVE,
                    old.createdAt(),
                    clock.instant(),
                    old.version());
        }
        return channels.save(replacement);
    }

    private static String maskEmail(String email) {
        int separator = email.indexOf('@');
        String local = email.substring(0, separator);
        return local.substring(0, 1) + "***@" + email.substring(separator + 1);
    }
}
