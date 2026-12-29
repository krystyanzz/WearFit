package com.wearfit.app

import com.wearfit.app.data.local.LoggedSetEntity
import com.wearfit.app.data.local.LoggedSetWithSessionTime
import com.wearfit.app.data.local.SetType
import com.wearfit.app.domain.ExerciseRecordBaseline
import com.wearfit.app.domain.PrKind
import com.wearfit.app.domain.ProgressCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressCalculatorTest {
    private val working = LoggedSetEntity(
        sessionId = 1, exerciseName = "Supino", setNumber = 1,
        weightKg = 60.0, reps = 10, loggedAt = 0
    )

    @Test fun epleyHandlesSingleRepAndInvalidInput() {
        assertEquals(80.0, ProgressCalculator.estimate1RmEpley(60.0, 10), 0.001)
        assertEquals(60.0, ProgressCalculator.estimate1RmEpley(60.0, 1), 0.001)
        assertEquals(0.0, ProgressCalculator.estimate1RmEpley(60.0, 0), 0.001)
        assertEquals(0.0, ProgressCalculator.estimate1RmEpley(-1.0, 10), 0.001)
    }

    @Test fun baselineIgnoresWarmupsIncompleteAndZeroRepSets() {
        val ignored = listOf(
            working.copy(weightKg = 120.0, setType = SetType.WARMUP),
            working.copy(weightKg = 100.0, completed = false),
            working.copy(weightKg = 200.0, reps = 0)
        )
        assertEquals(ExerciseRecordBaseline(), ProgressCalculator.computeBaseline(ignored))
        val baseline = ProgressCalculator.computeBaseline(
            ignored + working + working.copy(weightKg = 0.0, reps = 12, setType = SetType.FAILURE)
        )
        assertEquals(ExerciseRecordBaseline(60.0, 80.0, 12, true), baseline)
    }

    @Test fun recordsRequireHistoryAndAvoidFalseBodyweightPr() {
        val history = ExerciseRecordBaseline(60.0, 80.0, 12, true)
        fun record(kg: Double, reps: Int, type: SetType = SetType.WORKING) =
            ProgressCalculator.detectPrKind(kg, reps, type, history)

        assertEquals(PrKind.MAX_WEIGHT, record(65.0, 10))
        assertEquals(PrKind.ESTIMATED_1RM, record(60.0, 11, SetType.FAILURE))
        assertEquals(PrKind.BODYWEIGHT_REPS, record(0.0, 13))
        assertNull(record(0.0, 12))
        assertNull(record(60.0, 10))
        assertNull(record(65.0, 10, SetType.WARMUP))
        assertNull(ProgressCalculator.detectPrKind(65.0, 10, SetType.WORKING, ExerciseRecordBaseline()))

        // History with only weighted sets (maxBodyweightReps == 0) must not trigger false bodyweight PR
        val weightedOnlyHistory = ExerciseRecordBaseline(60.0, 80.0, 0, true)
        assertNull(ProgressCalculator.detectPrKind(0.0, 1, SetType.WORKING, weightedOnlyHistory))
    }

    @Test fun overallProgressGroupsByCatalogIdOrCaseInsensitiveNameAndCountsDistinctSessions() {
        val day = 86_400_000L
        val now = 100 * day
        fun row(session: Long, age: Long, set: LoggedSetEntity): LoggedSetWithSessionTime {
            val start = now - age
            return LoggedSetWithSessionTime(set.copy(sessionId = session), start, start + 1000)
        }
        val catalog = working.copy(catalogExerciseId = "bench")
        val result = ProgressCalculator.buildOverallProgress(
            listOf(
                row(1, 7 * day, catalog),
                row(1, 7 * day, catalog.copy(setNumber = 2, reps = 5)),
                row(2, 7 * day + 1, catalog.copy(exerciseName = "Supino reto")),
                row(3, 30 * day, working),
                row(4, 30 * day + 1, working.copy(exerciseName = "SUPINO")),
                row(5, -1, working),
                row(6, day, working.copy(setType = SetType.WARMUP)),
                row(7, day, working.copy(completed = false)),
                row(8, day, working.copy(weightKg = 200.0, reps = 0))
            ), now
        )
        assertEquals(1, result.workoutsLast7Days)
        assertEquals(3, result.workoutsLast30Days)
        assertEquals(2100.0, result.totalVolumeLast30DaysKg, 0.001)
        val groups = result.exerciseSummaries.associateBy { it.exerciseKey }
        assertEquals(setOf("bench", "supino"), groups.keys)
        val bench = groups.getValue("bench")
        assertEquals("Supino", bench.exerciseName)
        assertEquals(listOf(2L, 1L), bench.points.map { it.sessionId })
        assertEquals(2, bench.points.last().workingSetsCount)
        assertEquals(900.0, bench.points.last().totalVolumeKg, 0.001)
        assertEquals(listOf(4L, 3L), groups.getValue("supino").points.map { it.sessionId })
    }
}
