package com.jobradar.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;

class DiscordWebhookValidatorTest {

    @Test
    void allowsOnlyOfficialHttpsWebhookShapeWithPublicDns() throws Exception {
        DiscordWebhookValidator validator = new DiscordWebhookValidator(
                resolver(InetAddress.getByName("203.0.113.5")));

        assertThat(validator.validate(
                                "https://discord.com/api/webhooks/123456/valid_token-value"))
                .hasScheme("https")
                .hasHost("discord.com");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> validator.validate(
                        "https://discord.com.evil.example/api/webhooks/123/token"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> validator.validate(
                        "https://discord.com/api/webhooks/123/token?redirect=evil"));
    }

    @Test
    void rejectsPrivateDnsResolutionToReduceRebindingRisk() throws Exception {
        DiscordWebhookValidator validator = new DiscordWebhookValidator(
                resolver(InetAddress.getByName("127.0.0.1")));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> validator.validate(
                        "https://discord.com/api/webhooks/123/token"));
    }

    private static DiscordWebhookValidator.DnsResolver resolver(InetAddress address) {
        return new DiscordWebhookValidator.DnsResolver() {
            @Override
            public List<InetAddress> resolve(String host) {
                return List.of(address);
            }
        };
    }
}
