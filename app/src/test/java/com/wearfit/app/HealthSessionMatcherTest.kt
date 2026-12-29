package com.wearfit.app

import com.wearfit.app.data.health.HealthSessionMatcher
import com.wearfit.app.data.health.HealthSessionWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthSessionMatcherTest {
    private val minute = 60_000L
    private val exact = HealthSessionWindow("exact", 60 * minute, 90 * minute, "other")
    private val samsung = exact.copy(id = "watch", packageName = "com.sec.android.app.shealth")

    private fun match(vararg sessions: HealthSessionWindow) =
        HealthSessionMatcher.findBestMatchingSession(exact.startMillis, exact.endMillis, sessions.toList())

    @Test fun exactOverlapWinsOverPartialSamsungSession() {
        assertEquals(exact, match(samsung.copy(endMillis = 89 * minute), exact))
    }

    @Test fun requiresAtLeastHalfOverlapOfShorterDuration() {
        val unrelatedBefore = exact.copy(startMillis = 10 * minute, endMillis = 46 * minute)
        val tinyOverlap = exact.copy(startMillis = 0, endMillis = 61 * minute)
        val validOverlap = exact.copy(startMillis = 55 * minute, endMillis = 85 * minute) // 25/30 min
        assertNull(match(unrelatedBefore))
        assertNull(match(tinyOverlap))
        assertEquals(validOverlap, match(unrelatedBefore, tinyOverlap, validOverlap))
    }

    @Test fun closerStartBreaksOverlapTieBeforeProviderPreference() {
        val earlier = samsung.copy(startMillis = 58 * minute)
        assertEquals(exact, match(earlier, exact))
        assertEquals(exact, match(exact, earlier))
    }

    @Test fun samsungWinsOtherwiseIdenticalMatchesInEitherOrder() {
        assertEquals(samsung, match(exact, samsung))
        assertEquals(samsung, match(samsung, exact))
    }

    @Test fun rejectsEmptyOrInvalidWindows() {
        assertNull(HealthSessionMatcher.findBestMatchingSession(90 * minute, 60 * minute, listOf(exact)))
        assertNull(match())
        assertNull(match(exact.copy(startMillis = 90 * minute, endMillis = 60 * minute)))
    }
}
