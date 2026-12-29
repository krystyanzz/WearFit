package com.wearfit.app.data.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.wearfit.app.ui.ActiveWorkoutUi
import com.wearfit.protocol.STATE_PATH
import com.wearfit.protocol.WatchWorkoutState
import com.wearfit.protocol.wearableCall
import kotlinx.coroutines.tasks.await

class WearSyncManager(private val context: Context) {
    suspend fun push(state: WatchWorkoutState) {
        wearableCall {
            val request = PutDataRequest.create(STATE_PATH).setData(state.encode()).setUrgent()
            Wearable.getDataClient(context).putDataItem(request).await()
        }.onFailure { Log.w("WearSync", "Watch sync unavailable", it) }
    }
}

internal fun ActiveWorkoutUi.nextSet(focus: Int): Pair<Int, Int>? {
    for (offset in exercises.indices) {
        val index = (focus.coerceIn(exercises.indices) + offset) % exercises.size
        val set = exercises[index].sets.indexOfFirst { !it.completed }
        if (set >= 0) return index to set
    }
    return null
}

internal fun ActiveWorkoutUi?.watchState(restEnd: Long, focus: Int): WatchWorkoutState {
    if (this == null || isFinishing) return WatchWorkoutState()
    val target = nextSet(focus)
    val exercise = target?.let { exercises[it.first] }
    val set = target?.let { exercises[it.first].sets[it.second] }
    return WatchWorkoutState(
        isActive = true,
        planName = planName,
        exerciseName = exercise?.exerciseName.orEmpty(),
        setNumber = set?.setNumber ?: 0,
        totalSets = exercise?.sets?.size ?: 0,
        weightKg = set?.weightInput?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0,
        reps = set?.repsInput?.toIntOrNull() ?: 0,
        restEndsAtMillis = restEnd,
        completedSets = exercises.sumOf { ex -> ex.sets.count { it.completed } },
        totalWorkoutSets = exercises.sumOf { it.sets.size },
        setId = target?.let { "$sessionId:$startedAtMillis:${it.first}:${it.second}:${exercise?.exerciseName}" }.orEmpty()
    )
}
