package com.jobradar.notification;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class DiscordWebhookValidator {

    private static final Set<String> ALLOWED_HOSTS =
            Set.of("discord.com", "canary.discord.com", "ptb.discord.com");
    private static final Pattern PATH =
            Pattern.compile("^/api(?:/v\\d+)?/webhooks/\\d+/[A-Za-z0-9._-]+$");

    private final DnsResolver dnsResolver;

    public DiscordWebhookValidator(DnsResolver dnsResolver) {
        this.dnsResolver = dnsResolver;
    }

    public URI validate(String value) {
        final URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException | NullPointerException exception) {
            throw new IllegalArgumentException("Discord webhook URL is invalid");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(java.util.Locale.ROOT);
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !ALLOWED_HOSTS.contains(host)
                || uri.getPort() != -1
                || uri.getUserInfo() != null
                || uri.getFragment() != null
                || uri.getQuery() != null
                || !PATH.matcher(uri.getPath()).matches()) {
            throw new IllegalArgumentException("Only official HTTPS Discord webhook URLs are allowed");
        }
        for (InetAddress address : dnsResolver.resolve(host)) {
            if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()
                    || address.isMulticastAddress()) {
                throw new IllegalArgumentException("Discord webhook resolved to a private address");
            }
        }
        return uri;
    }

    @Component
    public static class DnsResolver {
        public List<InetAddress> resolve(String host) {
            try {
                return List.of(InetAddress.getAllByName(host));
            } catch (UnknownHostException exception) {
                throw new IllegalArgumentException("Discord webhook hostname cannot be resolved");
            }
        }
    }
}
