package net.murkas.realmap;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** How long a downloaded tile stays fresh, from the server's headers. No Minecraft classes, so it can be unit tested. */
final class CacheRules {
    /** Used only when a server sends no caching headers; the OpenStreetMap policy asks for at least 7 days then. */
    static final long DEFAULT_MS = Duration.ofDays(7).toMillis();
    /** Expired tiles stay this long for a cheap "has it changed?" request and for playing offline, then they are deleted. */
    static final long KEEP_EXPIRED_MS = Duration.ofDays(7).toMillis();
    private static final Pattern MAX_AGE = Pattern.compile("(?:^|[ ,])max-age=(\\d{1,9})");

    static long lifetime(String cacheControl, String expires, long now) {
        Matcher m = MAX_AGE.matcher(cacheControl == null ? "" : cacheControl);
        if (m.find()) return Long.parseLong(m.group(1)) * 1000;
        try {
            if (expires != null) return Math.max(0, ZonedDateTime.parse(expires, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now);
        } catch (DateTimeParseException ignored) {
            // an unreadable date counts as no date
        }
        return DEFAULT_MS;
    }

    /**
     * How long to leave a server alone after it refused a request, or 0 when the answer is not a refusal.
     * 401 and 403 mean blocked, 429 too many requests, and 5xx that the server itself is struggling.
     */
    static long refusalPause(int status, String retryAfter, long now) {
        boolean blocked = status == 401 || status == 403;
        if (!blocked && status != 429 && status < 500) return 0;
        long pause = blocked ? Duration.ofHours(1).toMillis() : Duration.ofMinutes(5).toMillis();
        return Math.min(Duration.ofDays(1).toMillis(), Math.max(pause, waitFrom(retryAfter, now)));
    }

    /** Retry-After holds either seconds or a date. */
    private static long waitFrom(String retryAfter, long now) {
        if (retryAfter == null) return 0;
        String v = retryAfter.trim();
        if (v.matches("\\d{1,9}")) return Long.parseLong(v) * 1000;
        try {
            return ZonedDateTime.parse(v, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now;
        } catch (DateTimeParseException ex) {
            return 0;
        }
    }

    static boolean shouldDelete(long expiresAt, long now) { return now - expiresAt > KEEP_EXPIRED_MS; }

    private CacheRules() {}
}
