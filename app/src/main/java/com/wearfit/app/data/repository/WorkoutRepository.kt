package com.wearfit.app.data.repository

import com.wearfit.app.BuildConfig
import java.util.UUID
import com.wearfit.app.data.ai.UserTrainingProfile
import android.content.Context
import androidx.room.withTransaction
import com.wearfit.app.data.local.WearFitDatabase
import com.wearfit.app.data.ai.CoachPersona
import com.wearfit.app.data.ai.CoachPersonaCatalog
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import com.wearfit.app.data.catalog.ExerciseCatalogImporter
import com.wearfit.app.data.local.ExerciseCatalogEntity
import com.wearfit.app.data.local.ExerciseTemplateEntity
import com.wearfit.app.data.local.LoggedSetEntity
import com.wearfit.app.data.local.LoggedSetWithSessionTime
import com.wearfit.app.data.local.WorkoutDao
import com.wearfit.app.data.local.WorkoutPlanEntity
import com.wearfit.app.data.local.WorkoutPlanWithExercises
import com.wearfit.app.data.local.WorkoutSessionEntity
import com.wearfit.app.data.local.WorkoutSessionWithSets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class WorkoutRepository(
    private val context: Context,
    private val dao: WorkoutDao
) {
    private val prefs by lazy {
        context.getSharedPreferences("wearfit_prefs", Context.MODE_PRIVATE)
    }
    private val coachPersonaCatalog by lazy { CoachPersonaCatalog(context) }

    fun getUserTrainingProfile() = UserTrainingProfile(
        goal = prefs.getString("profile.goal", null),
        daysPerWeek = prefs.getInt("profile.days", 0).takeIf { it in 3..6 },
        experienceLevel = prefs.getString("profile.level", null),
        equipmentFocus = prefs.getString("profile.equipment", null),
        limitations = prefs.getString("profile.limitations", null)
    )

    fun saveUserTrainingProfile(profile: UserTrainingProfile) {
        prefs.edit()
            .putString("profile.goal", profile.goal)
            .putString("profile.level", profile.experienceLevel)
            .putString("profile.equipment", profile.equipmentFocus)
            .putString("profile.limitations", profile.limitations)
            .apply {
                if (profile.daysPerWeek == null) remove("profile.days")
                else putInt("profile.days", profile.daysPerWeek)
            }.apply()
    }

    fun clearUserTrainingProfile() = saveUserTrainingProfile(UserTrainingProfile())

    val plans: Flow<List<WorkoutPlanWithExercises>> = dao.observePlansWithExercises()
    val sessions: Flow<List<WorkoutSessionWithSets>> = dao.observeCompletedSessionsWithSets()
    val allCompletedSets: Flow<List<LoggedSetWithSessionTime>> = dao.observeAllCompletedSetsWithSessionTime()

    suspend fun loadCoachPersonas(): List<CoachPersona> = withContext(Dispatchers.IO) {
        runCatching { coachPersonaCatalog.loadAll() }.getOrDefault(emptyList())
    }

    suspend fun ensureCatalogLoaded() = withContext(Dispatchers.IO) {
        if (dao.countCatalogExercises() > 0) return@withContext
        val imported = ExerciseCatalogImporter(context).loadFromAssets()
        if (imported.isNotEmpty()) {
            dao.insertCatalogExercises(imported)
        }
    }

    suspend fun searchCatalog(
        query: String = "",
        muscle: String = "",
        equipment: String = ""
    ): List<ExerciseCatalogEntity> {
        val normalized = ExerciseCatalogFormatter.normalizeForSearch(query)
        return dao.searchCatalog(normalized, muscle, equipment)
    }

    suspend fun getCatalogMuscles(): List<String> = dao.getDistinctCatalogMuscles()

    suspend fun getCatalogEquipments(): List<String> = dao.getDistinctCatalogEquipments()

    suspend fun getCatalogExerciseById(id: String): ExerciseCatalogEntity? =
        dao.getCatalogExerciseById(id)

    fun hasSeenOnboardingTutorial(): Boolean = prefs.getBoolean(KEY_TUTORIAL_SEEN, false)

    fun setOnboardingTutorialSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_TUTORIAL_SEEN, seen).apply()
    }

    suspend fun loadDefaultStarterPlans() = WearFitDatabase.getInstance(context).withTransaction {
        if (dao.countPlans() > 0) return@withTransaction

        val planA = dao.insertPlan(
            WorkoutPlanEntity(
                name = "Treino A — Peito & Tríceps",
                description = "Foco em empurrar com cargas progressivas"
            )
        )
        dao.insertExercises(
            listOf(
                ExerciseTemplateEntity(planId = planA, catalogExerciseId = "Barbell_Bench_Press_-_Medium_Grip", name = "Supino Reto com Barra - Pegada Média", muscleGroup = "Peito", targetSets = 4, targetReps = "8-10", restSeconds = 90, orderIndex = 0),
                ExerciseTemplateEntity(planId = planA, catalogExerciseId = "Barbell_Incline_Bench_Press_-_Medium_Grip", name = "Supino Inclinado com Barra - Pegada Média", muscleGroup = "Peito", targetSets = 3, targetReps = "10-12", restSeconds = 90, orderIndex = 1),
                ExerciseTemplateEntity(planId = planA, catalogExerciseId = "Dumbbell_Flyes", name = "Crucifixo com Halteres", muscleGroup = "Peito", targetSets = 3, targetReps = "12-15", restSeconds = 60, orderIndex = 2),
                ExerciseTemplateEntity(planId = planA, catalogExerciseId = "Triceps_Pushdown_-_Rope_Attachment", name = "Tríceps Pulley com Corda", muscleGroup = "Tríceps", targetSets = 3, targetReps = "10-12", restSeconds = 60, orderIndex = 3),
                ExerciseTemplateEntity(planId = planA, catalogExerciseId = "Cable_Lying_Triceps_Extension", name = "Tríceps Francês na Polia Deitado", muscleGroup = "Tríceps", targetSets = 3, targetReps = "10-12", restSeconds = 60, orderIndex = 4)
            )
        )

        val planB = dao.insertPlan(
            WorkoutPlanEntity(
                name = "Treino B — Costas & Bíceps",
                description = "Foco em puxar e controle excêntrico"
            )
        )
        dao.insertExercises(
            listOf(
                ExerciseTemplateEntity(planId = planB, catalogExerciseId = "Wide-Grip_Lat_Pulldown", name = "Pulldown com Pegada Larga", muscleGroup = "Dorsais", targetSets = 4, targetReps = "8-12", restSeconds = 90, orderIndex = 0),
                ExerciseTemplateEntity(planId = planB, catalogExerciseId = "Bent_Over_Barbell_Row", name = "Remada Curvada com Barra", muscleGroup = "Costas", targetSets = 4, targetReps = "8-10", restSeconds = 90, orderIndex = 1),
                ExerciseTemplateEntity(planId = planB, catalogExerciseId = "Seated_Cable_Rows", name = "Remada Sentada no Pulley", muscleGroup = "Costas", targetSets = 3, targetReps = "10-12", restSeconds = 75, orderIndex = 2),
                ExerciseTemplateEntity(planId = planB, catalogExerciseId = "Barbell_Curl", name = "Rosca Direta com Barra", muscleGroup = "Bíceps", targetSets = 3, targetReps = "10-12", restSeconds = 60, orderIndex = 3),
                ExerciseTemplateEntity(planId = planB, catalogExerciseId = "Hammer_Curls", name = "Rosca Martelo", muscleGroup = "Bíceps", targetSets = 3, targetReps = "10-12", restSeconds = 60, orderIndex = 4)
            )
        )

        val planC = dao.insertPlan(
            WorkoutPlanEntity(
                name = "Treino C — Pernas & Ombros",
                description = "Membros inferiores e deltoides"
            )
        )
        dao.insertExercises(
            listOf(
                ExerciseTemplateEntity(planId = planC, catalogExerciseId = "Barbell_Full_Squat", name = "Agachamento Livre com Barra", muscleGroup = "Quadríceps", targetSets = 4, targetReps = "6-10", restSeconds = 120, orderIndex = 0),
                ExerciseTemplateEntity(planId = planC, catalogExerciseId = "Leg_Press", name = "Leg Press", muscleGroup = "Quadríceps", targetSets = 4, targetReps = "10-12", restSeconds = 90, orderIndex = 1),
                ExerciseTemplateEntity(planId = planC, catalogExerciseId = "Leg_Extensions", name = "Extensão de Pernas", muscleGroup = "Quadríceps", targetSets = 3, targetReps = "12-15", restSeconds = 60, orderIndex = 2),
                ExerciseTemplateEntity(planId = planC, catalogExerciseId = "Dumbbell_Shoulder_Press", name = "Desenvolvimento de Ombros com Halteres", muscleGroup = "Ombros", targetSets = 3, targetReps = "8-12", restSeconds = 90, orderIndex = 3),
                ExerciseTemplateEntity(planId = planC, catalogExerciseId = "Dumbbell_Raise", name = "Elevação Lateral com Halteres", muscleGroup = "Ombros", targetSets = 4, targetReps = "12-15", restSeconds = 60, orderIndex = 4)
            )
        )
    }

    fun getPreferredWeightStepKg(): Double {
        return prefs.getFloat(KEY_WEIGHT_STEP, 2.5f).toDouble()
    }

    fun setPreferredWeightStepKg(stepKg: Double) {
        prefs.edit().putFloat(KEY_WEIGHT_STEP, stepKg.toFloat()).apply()
    }

    @Synchronized
    fun getOrCreateCoachDeviceId(): String =
        prefs.getString(KEY_COACH_DEVICE, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_COACH_DEVICE, it).apply()
        }

    fun getCoachProxyUrl(): String =
        prefs.getString(KEY_COACH_PROXY, null) ?: BuildConfig.COACH_PROXY_URL

    fun setCoachProxyUrl(url: String) {
        prefs.edit().putString(KEY_COACH_PROXY, url.trim().takeIf { it.isNotEmpty() }).apply()
    }

    fun getCoachApiKey(): String = prefs.getString(KEY_COACH_API_KEY, "").orEmpty()

    fun setCoachApiKey(key: String) {
        prefs.edit().putString(KEY_COACH_API_KEY, key.trim()).apply()
    }

    fun getCoachModelId(): String =
        prefs.getString(KEY_COACH_MODEL, "qwen/qwen-2.5-72b-instruct:free")
            .orEmpty()
            .ifBlank { "qwen/qwen-2.5-72b-instruct:free" }

    fun setCoachModelId(model: String) {
        prefs.edit().putString(KEY_COACH_MODEL, model.trim()).apply()
    }

    suspend fun getPlanWithExercises(planId: Long): WorkoutPlanWithExercises? {
        return dao.getPlanWithExercises(planId)
    }

    suspend fun createPlan(name: String, description: String): Long {
        return dao.insertPlan(
            WorkoutPlanEntity(
                name = name.trim(),
                description = description.trim()
            )
        )
    }

    suspend fun updatePlan(plan: WorkoutPlanEntity, name: String, description: String) {
        dao.updatePlan(
            plan.copy(
                name = name.trim(),
                description = description.trim()
            )
        )
    }

    suspend fun deletePlan(plan: WorkoutPlanEntity) {
        dao.deletePlan(plan)
    }

    suspend fun deleteAllPlans() {
        dao.deleteAllPlans()
    }

    suspend fun addExercise(
        planId: Long,
        catalogExerciseId: String?,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetReps: String,
        restSeconds: Int
    ): Long {
        val nextOrder = dao.getMaxExerciseOrderIndex(planId) + 1
        return dao.insertExercise(
            ExerciseTemplateEntity(
                planId = planId,
                catalogExerciseId = catalogExerciseId,
                name = name.trim(),
                muscleGroup = muscleGroup.trim(),
                targetSets = targetSets.coerceIn(1, 15),
                targetReps = targetReps.trim().ifEmpty { "8-12" },
                restSeconds = restSeconds.coerceIn(15, 600),
                orderIndex = nextOrder
            )
        )
    }

    suspend fun updateExercise(
        exercise: ExerciseTemplateEntity,
        targetSets: Int,
        targetReps: String,
        restSeconds: Int
    ) {
        dao.updateExercise(
            exercise.copy(
                targetSets = targetSets.coerceIn(1, 15),
                targetReps = targetReps.trim().ifEmpty { "8-12" },
                restSeconds = restSeconds.coerceIn(15, 600)
            )
        )
    }

    suspend fun swapExerciseOrder(first: ExerciseTemplateEntity, second: ExerciseTemplateEntity) {
        dao.swapExerciseOrder(first, second)
    }

    suspend fun replacePlanExercises(planId: Long, exercises: List<ExerciseTemplateEntity>) {
        dao.replacePlanExercises(planId, exercises)
    }

    suspend fun deleteExercise(exercise: ExerciseTemplateEntity) {
        dao.deleteExercise(exercise)
    }

    suspend fun getLastSessionSetsForExercise(
        catalogExerciseId: String?,
        exerciseName: String
    ): List<LoggedSetEntity> {
        val sessionId = dao.getLatestSessionIdForExercise(catalogExerciseId, exerciseName)
            ?: return emptyList()
        return dao.getCompletedSetsInSessionForExercise(sessionId, catalogExerciseId, exerciseName)
    }

    suspend fun getCompletedHistoryForExercise(
        catalogExerciseId: String?,
        exerciseName: String
    ): List<LoggedSetWithSessionTime> {
        return dao.getCompletedHistoryForExercise(catalogExerciseId, exerciseName)
    }

    suspend fun getActiveSession(): WorkoutSessionWithSets? {
        return dao.getActiveSessionWithSets()
    }

    suspend fun getRecentSessionsMissingHealthMetrics(sinceMillis: Long): List<WorkoutSessionEntity> {
        return dao.getRecentSessionsMissingHealthMetrics(sinceMillis)
    }

    suspend fun createDraftSession(
        planId: Long?,
        planName: String,
        startedAt: Long,
        initialSets: List<LoggedSetEntity>
    ): Long {
        val sessionId = dao.insertSession(
            WorkoutSessionEntity(
                planId = planId,
                planName = planName,
                startedAt = startedAt,
                endedAt = null
            )
        )
        dao.replaceSessionSets(sessionId, initialSets)
        return sessionId
    }

    suspend fun persistDraftProgress(
        session: WorkoutSessionEntity,
        sets: List<LoggedSetEntity>
    ) {
        dao.updateSession(session)
        dao.replaceSessionSets(session.id, sets)
    }

    suspend fun finishSession(
        session: WorkoutSessionEntity,
        completedSets: List<LoggedSetEntity>
    ) {
        dao.finishSessionWithSets(session, completedSets)
    }

    suspend fun discardDraftSession(sessionId: Long) {
        dao.deleteSessionById(sessionId)
    }

    suspend fun updateSessionHealthMetrics(
        session: WorkoutSessionEntity,
        linkedHealthSessionId: String?,
        avgHeartRateBpm: Long?,
        maxHeartRateBpm: Long?,
        activeCaloriesKcal: Int?
    ) {
        dao.updateSession(
            session.copy(
                linkedHealthSessionId = linkedHealthSessionId ?: session.linkedHealthSessionId,
                avgHeartRateBpm = avgHeartRateBpm ?: session.avgHeartRateBpm,
                maxHeartRateBpm = maxHeartRateBpm ?: session.maxHeartRateBpm,
                activeCaloriesKcal = activeCaloriesKcal ?: session.activeCaloriesKcal
            )
        )
    }

    suspend fun deleteSession(session: WorkoutSessionEntity) {
        dao.deleteSession(session)
    }

    companion object {
        private const val KEY_TUTORIAL_SEEN = "onboarding_tutorial_seen"
        private const val KEY_WEIGHT_STEP = "preferred_weight_step_kg"
        private const val KEY_COACH_DEVICE = "coach_device_id"
        private const val KEY_COACH_PROXY = "coach_proxy_url"
        private const val KEY_COACH_API_KEY = "coach_openrouter_api_key"
        private const val KEY_COACH_MODEL = "coach_openrouter_model"
    }
}
