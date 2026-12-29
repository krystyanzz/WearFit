package com.wearfit.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {

    // --- Catalog ---

    @Query("SELECT COUNT(*) FROM exercise_catalog")
    suspend fun countCatalogExercises(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogExercises(exercises: List<ExerciseCatalogEntity>)

    @Query(
        """
        SELECT * FROM exercise_catalog
        WHERE (:normalizedQuery = '' OR normalizedName LIKE '%' || :normalizedQuery || '%')
          AND (:muscle = '' OR primaryMuscle = :muscle)
          AND (:equipment = '' OR equipment = :equipment)
        ORDER BY name ASC
        LIMIT 120
        """
    )
    suspend fun searchCatalog(
        normalizedQuery: String,
        muscle: String,
        equipment: String
    ): List<ExerciseCatalogEntity>

    @Query("SELECT DISTINCT primaryMuscle FROM exercise_catalog WHERE primaryMuscle != '' ORDER BY primaryMuscle ASC")
    suspend fun getDistinctCatalogMuscles(): List<String>

    @Query("SELECT DISTINCT equipment FROM exercise_catalog WHERE equipment != '' ORDER BY equipment ASC")
    suspend fun getDistinctCatalogEquipments(): List<String>

    @Query("SELECT * FROM exercise_catalog WHERE id = :id LIMIT 1")
    suspend fun getCatalogExerciseById(id: String): ExerciseCatalogEntity?

    // --- Plans & Templates ---

    @Transaction
    @Query("SELECT * FROM workout_plans ORDER BY createdAt ASC")
    fun observePlansWithExercises(): Flow<List<WorkoutPlanWithExercises>>

    @Transaction
    @Query("SELECT * FROM workout_plans WHERE id = :planId")
    suspend fun getPlanWithExercises(planId: Long): WorkoutPlanWithExercises?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlan(plan: WorkoutPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: WorkoutPlanEntity)

    @Delete
    suspend fun deletePlan(plan: WorkoutPlanEntity)

    @Query("DELETE FROM workout_plans")
    suspend fun deleteAllPlans()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExercise(exercise: ExerciseTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExercises(exercises: List<ExerciseTemplateEntity>)

    @Update
    suspend fun updateExercise(exercise: ExerciseTemplateEntity)

    @Update
    suspend fun updateExercises(exercises: List<ExerciseTemplateEntity>)

    @Delete
    suspend fun deleteExercise(exercise: ExerciseTemplateEntity)

    @Query("DELETE FROM exercise_templates WHERE planId = :planId")
    suspend fun deleteExercisesForPlan(planId: Long)

    @Transaction
    suspend fun replacePlanExercises(planId: Long, exercises: List<ExerciseTemplateEntity>) {
        deleteExercisesForPlan(planId)
        if (exercises.isNotEmpty()) {
            insertExercises(
                exercises.mapIndexed { idx, ex ->
                    ex.copy(id = 0, planId = planId, orderIndex = idx)
                }
            )
        }
    }

    @Transaction
    suspend fun swapExerciseOrder(first: ExerciseTemplateEntity, second: ExerciseTemplateEntity) {
        updateExercises(
            listOf(
                first.copy(orderIndex = second.orderIndex),
                second.copy(orderIndex = first.orderIndex)
            )
        )
    }

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM exercise_templates WHERE planId = :planId")
    suspend fun getMaxExerciseOrderIndex(planId: Long): Int

    @Query("SELECT COUNT(*) FROM workout_plans")
    suspend fun countPlans(): Int

    // --- Sessions & Logged Sets ---

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE endedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeCompletedSessionsWithSets(): Flow<List<WorkoutSessionWithSets>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSessionWithSets(): WorkoutSessionWithSets?

    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE endedAt IS NOT NULL
          AND startedAt >= :sinceMillis
          AND (avgHeartRateBpm IS NULL OR activeCaloriesKcal IS NULL)
        ORDER BY startedAt DESC
        """
    )
    suspend fun getRecentSessionsMissingHealthMetrics(sinceMillis: Long): List<WorkoutSessionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Delete
    suspend fun deleteSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLoggedSets(sets: List<LoggedSetEntity>)

    @Query("DELETE FROM logged_sets WHERE sessionId = :sessionId")
    suspend fun deleteSetsForSession(sessionId: Long)

    @Transaction
    suspend fun replaceSessionSets(sessionId: Long, sets: List<LoggedSetEntity>) {
        deleteSetsForSession(sessionId)
        if (sets.isNotEmpty()) {
            insertLoggedSets(sets.map { it.copy(id = 0, sessionId = sessionId) })
        }
    }

    @Transaction
    suspend fun finishSessionWithSets(session: WorkoutSessionEntity, sets: List<LoggedSetEntity>) {
        updateSession(session)
        replaceSessionSets(session.id, sets)
    }

    @Query(
        """
        SELECT ls.sessionId FROM logged_sets ls
        INNER JOIN workout_sessions ws ON ws.id = ls.sessionId
        WHERE ws.endedAt IS NOT NULL
          AND ls.completed = 1
          AND (
            (:catalogId IS NOT NULL AND ls.catalogExerciseId = :catalogId)
            OR (:catalogId IS NULL AND ls.exerciseName = :exerciseName)
          )
        ORDER BY ws.startedAt DESC, ls.loggedAt DESC, ls.id DESC
        LIMIT 1
        """
    )
    suspend fun getLatestSessionIdForExercise(catalogId: String?, exerciseName: String): Long?

    @Query(
        """
        SELECT * FROM logged_sets
        WHERE sessionId = :sessionId
          AND completed = 1
          AND (
            (:catalogId IS NOT NULL AND catalogExerciseId = :catalogId)
            OR (:catalogId IS NULL AND exerciseName = :exerciseName)
          )
        ORDER BY setNumber ASC, id ASC
        """
    )
    suspend fun getCompletedSetsInSessionForExercise(
        sessionId: Long,
        catalogId: String?,
        exerciseName: String
    ): List<LoggedSetEntity>

    @Query(
        """
        SELECT ls.*, ws.startedAt AS sessionStartedAt, ws.endedAt AS sessionEndedAt
        FROM logged_sets ls
        INNER JOIN workout_sessions ws ON ws.id = ls.sessionId
        WHERE ws.endedAt IS NOT NULL
          AND ls.completed = 1
          AND (
            (:catalogId IS NOT NULL AND ls.catalogExerciseId = :catalogId)
            OR (:catalogId IS NULL AND ls.exerciseName = :exerciseName)
          )
        ORDER BY ws.startedAt ASC, ls.setNumber ASC
        """
    )
    suspend fun getCompletedHistoryForExercise(
        catalogId: String?,
        exerciseName: String
    ): List<LoggedSetWithSessionTime>

    @Query(
        """
        SELECT ls.*, ws.startedAt AS sessionStartedAt, ws.endedAt AS sessionEndedAt
        FROM logged_sets ls
        INNER JOIN workout_sessions ws ON ws.id = ls.sessionId
        WHERE ws.endedAt IS NOT NULL
          AND ls.completed = 1
        ORDER BY ws.startedAt ASC, ls.setNumber ASC
        """
    )
    fun observeAllCompletedSetsWithSessionTime(): Flow<List<LoggedSetWithSessionTime>>
}
