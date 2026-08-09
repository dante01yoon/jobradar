package com.jobradar.notificationworker;

import com.jobradar.notification.DeliveryAttemptResult;
import com.jobradar.notification.NotificationChannelType;
import com.jobradar.notification.NotificationMessage;
import com.jobradar.notification.NotificationMessageProvider;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailNotificationProvider implements NotificationMessageProvider {

    private final JavaMailSender mailSender;
    private final String from;

    public EmailNotificationProvider(
            JavaMailSender mailSender,
            @Value("${jobradar.notification.email-from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public NotificationChannelType supports() {
        return NotificationChannelType.EMAIL;
    }

    @Override
    public DeliveryAttemptResult send(NotificationMessage message) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(message.destination());
        mail.setSubject(message.title());
        mail.setText(message.body());
        try {
            mailSender.send(mail);
            return DeliveryAttemptResult.sent(null);
        } catch (MailAuthenticationException exception) {
            return DeliveryAttemptResult.permanent("SMTP_AUTHENTICATION_FAILED");
        } catch (MailSendException exception) {
            return DeliveryAttemptResult.unknown("SMTP_RESULT_UNKNOWN");
        } catch (MailException exception) {
            return DeliveryAttemptResult.retryable(
                    "SMTP_TEMPORARY_FAILURE", Duration.ofMinutes(2));
        }
    }
}
