package com.jobradar.posting;

import com.jobradar.collection.CollectedPosting;
import com.jobradar.collection.SourceItemKeyFactory;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PostingNormalizer {

    private static final Pattern CAREER_NUMBER = Pattern.compile("(\\d+)");

    private PostingNormalizer() {}

    public static NormalizedPosting normalize(long companyId, CollectedPosting collected) {
        Objects.requireNonNull(collected, "collected");
        String title = displayText(collected.title());
        String description = displayText(collected.description());
        String location = nullableDisplayText(collected.location());
        String careerText = nullableDisplayText(collected.career());
        String employmentType = nullableDisplayText(collected.employmentType());
        String stableTarget = firstNonBlank(collected.applyUrl(), collected.sourceUrl());
        String canonicalUrl = SourceItemKeyFactory.canonicalizeUrl(stableTarget);
        CareerBounds career = careerBounds(careerText);
        String identityFingerprint = sha256(String.join(
                "\u001f",
                Long.toString(companyId),
                comparableText(title),
                comparableText(location),
                comparableText(employmentType),
                canonicalUrl));
        String contentHash = sha256(String.join(
                "\u001f",
                comparableText(description),
                comparableText(careerText),
                instantText(collected.publishedAt()),
                instantText(collected.expiresAt())));
        return new NormalizedPosting(
                companyId,
                nullableDisplayText(collected.externalPostingId()),
                collected.sourceItemKey(),
                canonicalUrl,
                title,
                description,
                location,
                career.minimum(),
                career.maximum(),
                careerText,
                employmentType,
                collected.publishedAt(),
                collected.expiresAt(),
                identityFingerprint,
                contentHash);
    }

    private static CareerBounds careerBounds(String careerText) {
        if (careerText == null) {
            return new CareerBounds(null, null);
        }
        Matcher matcher = CAREER_NUMBER.matcher(careerText);
        Integer minimum = matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
        Integer maximum = matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
        return new CareerBounds(minimum, maximum);
    }

    private static String displayText(String value) {
        String normalized = nullableDisplayText(value);
        if (normalized == null) {
            throw new IllegalArgumentException("Required posting text must not be blank");
        }
        return normalized;
    }

    private static String nullableDisplayText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC).trim().replaceAll("\\s+", " ");
    }

    private static String comparableText(String value) {
        return value == null ? "<null>" : value.toLowerCase(Locale.ROOT);
    }

    private static String instantText(Instant value) {
        return value == null ? "<null>" : value.toString();
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record CareerBounds(Integer minimum, Integer maximum) {}
}
