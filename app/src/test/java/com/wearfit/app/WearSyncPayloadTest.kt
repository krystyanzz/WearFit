package com.wearfit.app

import com.wearfit.app.data.wear.watchState
import com.wearfit.app.ui.ActiveExerciseUi
import com.wearfit.app.ui.ActiveSetUi
import com.wearfit.app.ui.ActiveWorkoutUi
import com.wearfit.protocol.*
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test

class WearSyncPayloadTest {
    private val exercise = ActiveExerciseUi(
        null, "Supino", "Peito", targetReps = "10", restSeconds = 60, previousBestHint = null,
        sets = listOf(ActiveSetUi(1, weightInput = "25", repsInput = "10", completed = true),
            ActiveSetUi(2, weightInput = "27.5", repsInput = "8"))
    )
    private val workout = ActiveWorkoutUi(1, null, "Força", 42, listOf(exercise))

    @Test fun sendsNextPendingSetAndAbsoluteDeadline() {
        val state = workout.watchState(1800000000123, 0)
        assertEquals(WatchWorkoutState(true, "Força", "Supino", 2, 2, 27.5, 8,
            1800000000123, 1, 2, "1:42:0:1:Supino"), WatchWorkoutState.decode(state.encode()))
    }

    @Test fun followsFocusAndWrapsAfterLastExercise() {
        val second = exercise.copy(exerciseName = "Remada")
        assertEquals("Remada", workout.copy(exercises = listOf(exercise, second)).watchState(0, 1).exerciseName)
        assertEquals("Supino", workout.copy(exercises = listOf(exercise, second.copy(sets = emptyList())))
            .watchState(0, 1).exerciseName)
    }

    @Test fun allCompleteKeepsRestButHasNoTarget() {
        val done = workout.copy(exercises = listOf(exercise.copy(sets = exercise.sets.take(1))))
        assertEquals(WatchWorkoutState(true, "Força", restEndsAtMillis = 123, completedSets = 1,
            totalWorkoutSets = 1), done.watchState(123, 0))
        assertEquals(WatchWorkoutState(), done.copy(isFinishing = true).watchState(123, 0))
        assertEquals(WatchWorkoutState(), null.watchState(123, 0))
    }

    @Test(expected = CancellationException::class)
    fun propagatesCancellation() {
        wearableCall<Unit> { throw CancellationException() }
    }
}
