package com.wearfit.protocol

import kotlinx.coroutines.CancellationException
import org.json.JSONException
import org.json.JSONObject

const val STATE_PATH = "/wearfit/workout/state"
const val ACTION_PATH = "/wearfit/workout/action"

data class WatchWorkoutState(
    val isActive: Boolean = false,
    val planName: String = "",
    val exerciseName: String = "",
    val setNumber: Int = 0,
    val totalSets: Int = 0,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val restEndsAtMillis: Long = 0,
    val completedSets: Int = 0,
    val totalWorkoutSets: Int = 0,
    val setId: String = ""
) {
    fun encode() = JSONObject()
        .put("isActive", isActive)
        .put("planName", planName)
        .put("exerciseName", exerciseName)
        .put("setNumber", setNumber)
        .put("totalSets", totalSets)
        .put("weightKg", weightKg)
        .put("reps", reps)
        .put("restEndsAtMillis", restEndsAtMillis)
        .put("completedSets", completedSets)
        .put("totalWorkoutSets", totalWorkoutSets)
        .put("setId", setId)
        .toString().encodeToByteArray()

    companion object {
        fun decode(bytes: ByteArray): WatchWorkoutState? = parse(bytes) {
            if (!getBoolean("isActive")) return@parse WatchWorkoutState()
            WatchWorkoutState(
                true, getString("planName"), getString("exerciseName"),
                getInt("setNumber"), getInt("totalSets"), getDouble("weightKg"),
                getInt("reps"), getLong("restEndsAtMillis"), getInt("completedSets"),
                getInt("totalWorkoutSets"), optString("setId")
            ).takeIf {
                it.weightKg.isFinite() && it.weightKg >= 0 && it.reps >= 0 &&
                    it.setNumber in 0..it.totalSets && it.restEndsAtMillis >= 0 &&
                    it.completedSets in 0..it.totalWorkoutSets
            }
        }
    }
}

enum class Action {
    COMPLETE_SET, ADJUST_WEIGHT_PLUS, ADJUST_WEIGHT_MINUS, SKIP_REST, ADD_REST_30S, LIVE_BPM
}

data class WatchAction(val action: Action, val setId: String = "", val bpm: Int = 0) {
    fun encode() = JSONObject().apply {
        put("action", action.name)
        if (setId.isNotEmpty()) put("setId", setId)
        if (action == Action.LIVE_BPM) put("bpm", bpm)
    }.toString().encodeToByteArray()

    companion object {
        fun decode(bytes: ByteArray): WatchAction? = parse(bytes) {
            val action = Action.entries.find { it.name == optString("action") } ?: return@parse null
            WatchAction(action, optString("setId"), optInt("bpm")).takeIf {
                action != Action.LIVE_BPM || it.bpm in 1..300
            }
        }
    }
}

private fun <T> parse(bytes: ByteArray, read: JSONObject.() -> T?): T? = try {
    JSONObject(bytes.decodeToString()).read()
} catch (_: JSONException) {
    null
}

internal inline fun <T> wearableCall(block: () -> T): Result<T> =
    runCatching(block).onFailure { if (it is CancellationException) throw it }
