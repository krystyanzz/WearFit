package com.wearfit.app.domain

import com.wearfit.app.data.local.LoggedSetEntity
import com.wearfit.app.data.local.LoggedSetWithSessionTime
import com.wearfit.app.data.local.SetType

enum class PrKind { MAX_WEIGHT, ESTIMATED_1RM, BODYWEIGHT_REPS }

data class ExerciseRecordBaseline(
    val maxWeightKg: Double = 0.0,
    val bestEstimated1RmKg: Double = 0.0,
    val maxBodyweightReps: Int = 0,
    val hasHistory: Boolean = false
)

data class PersonalRecordBadge(
    val exerciseName: String,
    val weightKg: Double,
    val reps: Int,
    val estimated1RmKg: Double,
    val kind: PrKind
)

data class ExerciseSessionPoint(
    val sessionId: Long,
    val sessionStartedAt: Long,
    val maxWeightKg: Double,
    val bestEstimated1RmKg: Double,
    val totalVolumeKg: Double,
    val workingSetsCount: Int
)

data class ExerciseProgressSummary(
    val exerciseKey: String,
    val catalogExerciseId: String?,
    val exerciseName: String,
    val bestWeightKg: Double,
    val bestEstimated1RmKg: Double,
    val maxBodyweightReps: Int,
    val totalSessions: Int,
    val points: List<ExerciseSessionPoint>
)

data class OverallProgressSummary(
    val workoutsLast7Days: Int,
    val workoutsLast30Days: Int,
    val totalVolumeLast30DaysKg: Double,
    val exerciseSummaries: List<ExerciseProgressSummary>
)

object ProgressCalculator {
    private const val DAY_MILLIS = 86_400_000L

    fun estimate1RmEpley(weightKg: Double, reps: Int): Double = when {
        weightKg <= 0.0 || reps <= 0 -> 0.0
        reps == 1 -> weightKg
        else -> weightKg * (1.0 + reps / 30.0)
    }

    private fun LoggedSetEntity.countsForProgress() =
        completed && setType != SetType.WARMUP && reps > 0

    fun computeBaseline(historySets: List<LoggedSetEntity>): ExerciseRecordBaseline {
        val sets = historySets.filter { it.countsForProgress() }
        return ExerciseRecordBaseline(
            maxWeightKg = sets.maxOfOrNull { it.weightKg } ?: 0.0,
            bestEstimated1RmKg = sets.maxOfOrNull { estimate1RmEpley(it.weightKg, it.reps) } ?: 0.0,
            maxBodyweightReps = sets.filter { it.weightKg == 0.0 }.maxOfOrNull { it.reps } ?: 0,
            hasHistory = sets.isNotEmpty()
        )
    }

    fun detectPrKind(
        weightKg: Double,
        reps: Int,
        setType: SetType,
        baseline: ExerciseRecordBaseline
    ): PrKind? {
        if (setType == SetType.WARMUP || !baseline.hasHistory || reps <= 0) return null
        return when {
            weightKg == 0.0 && baseline.maxBodyweightReps > 0 && reps > baseline.maxBodyweightReps -> PrKind.BODYWEIGHT_REPS
            weightKg <= 0.0 -> null
            weightKg > baseline.maxWeightKg -> PrKind.MAX_WEIGHT
            estimate1RmEpley(weightKg, reps) > baseline.bestEstimated1RmKg + 0.05 -> PrKind.ESTIMATED_1RM
            else -> null
        }
    }

    fun buildOverallProgress(
        allSets: List<LoggedSetWithSessionTime>,
        nowMillis: Long = System.currentTimeMillis()
    ): OverallProgressSummary {
        val sets = allSets.filter { it.set.countsForProgress() && it.sessionStartedAt <= nowMillis }
        val recent = sets.filter { it.sessionStartedAt >= nowMillis - 30 * DAY_MILLIS }
            .groupBy { it.set.sessionId }
        val summaries = sets.groupBy { it.set.catalogExerciseId ?: it.set.exerciseName.lowercase() }
            .map { (key, entries) -> summarize(key, entries) }
            .sortedWith(compareByDescending<ExerciseProgressSummary> { it.totalSessions }
                .thenBy { it.exerciseName.lowercase() })
        return OverallProgressSummary(
            workoutsLast7Days = recent.values.count { it.first().sessionStartedAt >= nowMillis - 7 * DAY_MILLIS },
            workoutsLast30Days = recent.size,
            totalVolumeLast30DaysKg = recent.values.sumOf { it.volume() },
            exerciseSummaries = summaries
        )
    }

    private fun List<LoggedSetWithSessionTime>.volume() = sumOf { it.set.weightKg * it.set.reps }

    private fun summarize(key: String, entries: List<LoggedSetWithSessionTime>): ExerciseProgressSummary {
        val latest = entries.maxBy { it.sessionStartedAt }.set
        val points = entries.groupBy { it.set.sessionId }.map { (id, rows) ->
            ExerciseSessionPoint(
                sessionId = id,
                sessionStartedAt = rows.first().sessionStartedAt,
                maxWeightKg = rows.maxOf { it.set.weightKg },
                bestEstimated1RmKg = rows.maxOf { estimate1RmEpley(it.set.weightKg, it.set.reps) },
                totalVolumeKg = rows.volume(),
                workingSetsCount = rows.size
            )
        }.sortedBy { it.sessionStartedAt }
        return ExerciseProgressSummary(
            exerciseKey = key,
            catalogExerciseId = latest.catalogExerciseId,
            exerciseName = latest.exerciseName,
            bestWeightKg = points.maxOf { it.maxWeightKg },
            bestEstimated1RmKg = points.maxOf { it.bestEstimated1RmKg },
            maxBodyweightReps = entries.filter { it.set.weightKg == 0.0 }.maxOfOrNull { it.set.reps } ?: 0,
            totalSessions = points.size,
            points = points
        )
    }
}
