package com.wearfit.app.data.health

import kotlin.math.abs

data class HealthSessionWindow(
    val id: String,
    val startMillis: Long,
    val endMillis: Long,
    val packageName: String
)

object HealthSessionMatcher {
    internal const val DEFAULT_TOLERANCE = 15 * 60_000L

    fun findBestMatchingSession(
        workoutStartMillis: Long,
        workoutEndMillis: Long,
        candidates: List<HealthSessionWindow>,
        toleranceMillis: Long = DEFAULT_TOLERANCE
    ): HealthSessionWindow? {
        if (workoutEndMillis <= workoutStartMillis || toleranceMillis < 0) return null
        val workoutDuration = workoutEndMillis - workoutStartMillis

        return candidates.asSequence()
            .filter { candidate ->
                if (candidate.endMillis <= candidate.startMillis) return@filter false
                if (candidate.endMillis < workoutStartMillis - toleranceMillis) return@filter false
                if (candidate.startMillis > workoutEndMillis + toleranceMillis) return@filter false

                val overlap = (minOf(workoutEndMillis, candidate.endMillis) -
                    maxOf(workoutStartMillis, candidate.startMillis)).coerceAtLeast(0L)
                val minDuration = minOf(workoutDuration, candidate.endMillis - candidate.startMillis)
                // Require at least 50% overlap of the shorter duration to avoid linking unrelated workouts
                overlap > 0L && overlap * 2L >= minDuration
            }
            .maxWithOrNull(
                compareBy<HealthSessionWindow> {
                    (minOf(workoutEndMillis, it.endMillis) -
                        maxOf(workoutStartMillis, it.startMillis)).coerceAtLeast(0L)
                }.thenByDescending { abs(it.startMillis - workoutStartMillis) }
                    .thenBy { it.packageName == "com.sec.android.app.shealth" }
            )
    }
}
