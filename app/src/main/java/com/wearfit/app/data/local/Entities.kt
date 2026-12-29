package com.wearfit.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter

enum class SetType(val shortLabel: String, val displayLabel: String) {
    WARMUP("A", "Aquecimento"),
    WORKING("T", "Trabalho"),
    FAILURE("F", "Falha");

    fun next(): SetType = when (this) {
        WORKING -> FAILURE
        FAILURE -> WARMUP
        WARMUP -> WORKING
    }
}

class RoomConverters {
    @TypeConverter
    fun fromSetType(value: SetType): String = value.name

    @TypeConverter
    fun toSetType(value: String): SetType =
        runCatching { SetType.valueOf(value) }.getOrDefault(SetType.WORKING)
}

@Entity(
    tableName = "exercise_catalog",
    indices = [
        Index("normalizedName"),
        Index("primaryMuscle"),
        Index("equipment")
    ]
)
data class ExerciseCatalogEntity(
    @PrimaryKey val id: String,
    val name: String,
    val normalizedName: String,
    val primaryMuscle: String,
    val secondaryMuscles: String = "",
    val equipment: String = "",
    val category: String = "",
    val level: String = "",
    val instructions: String = ""
)

@Entity(tableName = "workout_plans")
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exercise_templates",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("planId"), Index("catalogExerciseId")]
)
data class ExerciseTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val catalogExerciseId: String? = null,
    val name: String,
    val muscleGroup: String = "",
    val targetSets: Int = 3,
    val targetReps: String = "8-12",
    val restSeconds: Int = 90,
    val orderIndex: Int = 0
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long?,
    val planName: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val notes: String = "",
    val linkedHealthSessionId: String? = null,
    val avgHeartRateBpm: Long? = null,
    val maxHeartRateBpm: Long? = null,
    val activeCaloriesKcal: Int? = null
)

@Entity(
    tableName = "logged_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("sessionId"),
        Index("exerciseName"),
        Index("catalogExerciseId")
    ]
)
data class LoggedSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val catalogExerciseId: String? = null,
    val exerciseName: String,
    val setNumber: Int,
    val setType: SetType = SetType.WORKING,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean = true,
    val loggedAt: Long = System.currentTimeMillis()
)

data class WorkoutPlanWithExercises(
    @Embedded val plan: WorkoutPlanEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "planId"
    )
    val exercises: List<ExerciseTemplateEntity>
) {
    val sortedExercises: List<ExerciseTemplateEntity>
        get() = exercises.sortedBy { it.orderIndex }
}

data class WorkoutSessionWithSets(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val sets: List<LoggedSetEntity>
) {
    val totalVolumeKg: Double
        get() = sets.filter { it.completed && it.setType != SetType.WARMUP && it.reps > 0 }
            .sumOf { it.weightKg * it.reps }

    val completedSetsCount: Int
        get() = sets.count { it.completed }
}

data class LoggedSetWithSessionTime(
    @Embedded val set: LoggedSetEntity,
    val sessionStartedAt: Long,
    val sessionEndedAt: Long
)
