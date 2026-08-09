package com.jobradar.collection;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class SourceItemKeyFactory {

    private static final Set<String> TRACKING_PARAMETERS =
            Set.of("ref", "referrer", "source", "campaign", "fbclid", "gclid", "gh_src");

    private SourceItemKeyFactory() {}

    public static String create(
            String externalPostingId, String sourceUrl, String applyUrl, String title) {
        if (externalPostingId != null && !externalPostingId.isBlank()) {
            return "external:" + externalPostingId.trim();
        }
        String stableUrl = firstNonBlank(sourceUrl, applyUrl);
        if (stableUrl != null) {
            return "url:" + sha256(canonicalizeUrl(stableUrl));
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException(
                    "A source item needs an external id, stable URL, or title fallback");
        }
        return "fallback:" + sha256(title.trim().toLowerCase(Locale.ROOT));
    }

    public static String canonicalizeUrl(String value) {
        try {
            URI uri = new URI(value.trim());
            String query = uri.getRawQuery();
            String canonicalQuery = query == null
                    ? null
                    : Arrays.stream(query.split("&"))
                            .filter(parameter -> {
                                String name = parameter.split("=", 2)[0].toLowerCase(Locale.ROOT);
                                return !name.startsWith("utm_") && !TRACKING_PARAMETERS.contains(name);
                            })
                            .sorted()
                            .collect(Collectors.joining("&"));
            if (canonicalQuery != null && canonicalQuery.isBlank()) {
                canonicalQuery = null;
            }
            return new URI(
                            uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT),
                            uri.getUserInfo(),
                            uri.getHost() == null ? null : uri.getHost().toLowerCase(Locale.ROOT),
                            normalizePort(uri),
                            uri.getPath(),
                            canonicalQuery,
                            null)
                    .toASCIIString();
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("Invalid source URL: " + value, exception);
        }
    }

    private static int normalizePort(URI uri) {
        if (("https".equalsIgnoreCase(uri.getScheme()) && uri.getPort() == 443)
                || ("http".equalsIgnoreCase(uri.getScheme()) && uri.getPort() == 80)) {
            return -1;
        }
        return uri.getPort();
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second != null && !second.isBlank() ? second : null;
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
