package com.wearfit.app.data.health

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.temporal.ChronoUnit

enum class HealthAvailability { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

data class WorkoutHealthMetrics(
    val linkedHealthSessionId: String?,
    val avgHeartRateBpm: Long?,
    val maxHeartRateBpm: Long?,
    val activeCaloriesKcal: Int?
)

data class HealthOverview(
    val availability: HealthAvailability = HealthAvailability.UNAVAILABLE,
    val hasAnyPermission: Boolean = false,
    val hasAllPermissions: Boolean = false,
    val canReadExercise: Boolean = false,
    val canReadHeartRate: Boolean = false,
    val canReadCalories: Boolean = false,
    val last7DaysAvgHeartRateBpm: Long? = null,
    val last7DaysCaloriesKcal: Int? = null,
    val statusMessage: String? = null
)

class HealthConnectManager(private val context: Context) {
    private val exercise = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    private val heartRate = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val active = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
    private val total = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    val requiredPermissions: Set<String> = setOf(exercise, heartRate, active, total)

    fun checkAvailability(): HealthAvailability = readSafely {
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.UPDATE_REQUIRED
            else -> HealthAvailability.UNAVAILABLE
        }
    } ?: HealthAvailability.UNAVAILABLE

    suspend fun hasAllPermissions(): Boolean = checkAvailability() == HealthAvailability.AVAILABLE &&
        readSafely {
            HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
                .containsAll(requiredPermissions)
        } == true

    suspend fun loadOverview(): HealthOverview {
        val availability = checkAvailability()
        if (availability != HealthAvailability.AVAILABLE) return HealthOverview(availability)
        return readSafely {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            val end = Instant.now()
            val metrics = client.readMetrics(
                granted = granted,
                start = end.minus(7, ChronoUnit.DAYS),
                end = end,
                allowTotalCaloriesFallback = true
            )
            HealthOverview(
                availability = availability,
                hasAnyPermission = requiredPermissions.any { it in granted },
                hasAllPermissions = granted.containsAll(requiredPermissions),
                canReadExercise = exercise in granted,
                canReadHeartRate = heartRate in granted,
                canReadCalories = active in granted || total in granted,
                last7DaysAvgHeartRateBpm = metrics.avgHeartRateBpm,
                last7DaysCaloriesKcal = metrics.activeCaloriesKcal
            )
        } ?: HealthOverview(availability, statusMessage = "Erro ao consultar o Health Connect.")
    }

    suspend fun readWorkoutMetrics(startedAtMillis: Long, endedAtMillis: Long): WorkoutHealthMetrics {
        val empty = WorkoutHealthMetrics(null, null, null, null)
        if (endedAtMillis <= startedAtMillis || checkAvailability() != HealthAvailability.AVAILABLE) return empty
        return readSafely {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            val session = if (exercise in granted) {
                readSafely { client.matchSession(startedAtMillis, endedAtMillis) }
            } else null
            client.readMetrics(
                granted,
                Instant.ofEpochMilli(session?.startMillis ?: startedAtMillis),
                Instant.ofEpochMilli(session?.endMillis ?: endedAtMillis),
                session?.id
            )
        } ?: empty
    }

    private suspend fun HealthConnectClient.matchSession(start: Long, end: Long): HealthSessionWindow? {
        val tolerance = HealthSessionMatcher.DEFAULT_TOLERANCE
        val range = TimeRangeFilter.between(
            Instant.ofEpochMilli(start).minusMillis(tolerance),
            Instant.ofEpochMilli(end).plusMillis(tolerance)
        )
        val candidates = mutableListOf<HealthSessionWindow>()
        var token: String? = null
        do {
            val page = readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = range,
                    pageToken = token
                )
            )
            page.records.mapTo(candidates) {
                HealthSessionWindow(
                    it.metadata.id, it.startTime.toEpochMilli(), it.endTime.toEpochMilli(),
                    it.metadata.dataOrigin.packageName
                )
            }
            token = page.pageToken
        } while (!token.isNullOrEmpty())
        return HealthSessionMatcher.findBestMatchingSession(start, end, candidates)
    }

    private suspend fun HealthConnectClient.readMetrics(
        granted: Set<String>,
        start: Instant,
        end: Instant,
        sessionId: String? = null,
        allowTotalCaloriesFallback: Boolean = false
    ): WorkoutHealthMetrics {
        val range = TimeRangeFilter.between(start, end)
        // Separate requests preserve partial results if a permission changes mid-read.
        val bpm = if (heartRate in granted) readSafely {
            aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX), range))
        } else null
        val activeEnergy = if (active in granted) readSafely {
            val metric = ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
            aggregate(AggregateRequest(setOf(metric), range))[metric]
        } else null
        val energy = activeEnergy ?: if (allowTotalCaloriesFallback && total in granted) readSafely {
            val metric = TotalCaloriesBurnedRecord.ENERGY_TOTAL
            aggregate(AggregateRequest(setOf(metric), range))[metric]
        } else null
        return WorkoutHealthMetrics(
            linkedHealthSessionId = sessionId,
            avgHeartRateBpm = bpm?.get(HeartRateRecord.BPM_AVG),
            maxHeartRateBpm = bpm?.get(HeartRateRecord.BPM_MAX),
            activeCaloriesKcal = energy?.inKilocalories?.toInt()
        )
    }

    private inline fun <T> readSafely(block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("HealthConnectManager", "Falha na leitura do Health Connect (${e.javaClass.simpleName})")
        null
    }
}
