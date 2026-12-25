package net.murkas.realmap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CacheRulesTest {
    private static final long NOW = Instant.parse("2026-12-25T09:00:00Z").toEpochMilli();

    @Test void maxAgeWins() {
        assertEquals(91_431_000, CacheRules.lifetime("max-age=91431, stale-while-revalidate=604800", "Fri, 25 Dec 2026 10:00:00 GMT", NOW));
        assertEquals(604_800_000, CacheRules.lifetime("public, max-age=604800", null, NOW));
    }

    @Test void ignoresSharedCacheAge() {
        assertEquals(CacheRules.DEFAULT_MS, CacheRules.lifetime("s-maxage=5", null, NOW));
    }

    @Test void fallsBackToExpires() {
        assertEquals(3_600_000, CacheRules.lifetime(null, "Fri, 25 Dec 2026 10:00:00 GMT", NOW));
        assertEquals(0, CacheRules.lifetime(null, "Thu, 24 Dec 2026 10:00:00 GMT", NOW));
    }

    @Test void sevenDaysWithoutHeaders() {
        assertEquals(CacheRules.DEFAULT_MS, CacheRules.lifetime(null, null, NOW));
        assertEquals(CacheRules.DEFAULT_MS, CacheRules.lifetime("", "0", NOW));
    }

    @Test void deletesOnlyLongExpired() {
        assertFalse(CacheRules.shouldDelete(NOW - 1000, NOW));
        assertTrue(CacheRules.shouldDelete(NOW - CacheRules.KEEP_EXPIRED_MS - 1, NOW));
    }

    @Test void refusalsPauseTheServer() {
        long minute = 60_000;
        assertEquals(60 * minute, CacheRules.refusalPause(403, null, NOW));
        assertEquals(5 * minute, CacheRules.refusalPause(429, null, NOW));
        assertEquals(5 * minute, CacheRules.refusalPause(503, "10", NOW));
        assertEquals(20 * minute, CacheRules.refusalPause(429, "1200", NOW));
        assertEquals(60 * minute, CacheRules.refusalPause(503, "Fri, 25 Dec 2026 10:00:00 GMT", NOW));
        assertEquals(24 * 60 * minute, CacheRules.refusalPause(429, "999999999", NOW));
    }

    @Test void ordinaryAnswersDoNot() {
        for (int status : new int[] {200, 304, 404}) assertEquals(0, CacheRules.refusalPause(status, "60", NOW));
    }
}
