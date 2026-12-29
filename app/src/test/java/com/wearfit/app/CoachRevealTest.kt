package com.wearfit.app

import com.wearfit.app.ui.CoachReveal
import com.wearfit.app.ui.remainingThinkingMs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoachRevealTest {
    @Test
    fun onlyWaitsForRemainingThinkingTime() {
        assertEquals(850L, remainingThinkingMs(0))
        assertEquals(100L, remainingThinkingMs(750))
        assertEquals(0L, remainingThinkingMs(850))
        assertEquals(0L, remainingThinkingMs(1250))
    }

    @Test
    fun pausesAtSentenceBoundariesAndPreservesSurrogatePairs() = runTest {
        for (separator in ".!?\n") {
            val text = "Oi💪a${separator}fim"
            val reveal = CoachReveal(1)
            launch { reveal.play(text) }
            advanceTimeBy(18)
            assertEquals("Oi💪", text.take(reveal.visibleEnd.value))
            advanceTimeBy(78)
            assertEquals("Oi💪a$separator", text.take(reveal.visibleEnd.value))
            runCurrent()
            assertEquals(text.length, reveal.visibleEnd.value)
        }
    }

    @Test
    fun cancellationStopsFurtherUpdates() = runTest {
        val reveal = CoachReveal(2)
        val job = launch { reveal.play("Uma resposta longa") }
        runCurrent()
        job.cancel()
        advanceTimeBy(1000)
        assertEquals(3, reveal.visibleEnd.value)
    }
}
