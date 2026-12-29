package com.wearfit.app.ui

import com.wearfit.app.data.ai.UserTrainingProfile
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wearfit.app.data.ai.CoachPersona
import com.wearfit.app.data.ai.CoachPersonaCatalog
import com.wearfit.app.data.ai.CoachSplitComparator
import com.wearfit.app.data.ai.CoachSuggestedExercise
import com.wearfit.app.data.ai.CoachSuggestedPlan
import com.wearfit.app.data.ai.CoachTurn
import com.wearfit.app.data.ai.CoachWorkoutSplit
import com.wearfit.app.data.ai.WorkoutCoachParser
import com.wearfit.app.data.ai.WorkoutCoachService
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import com.wearfit.app.data.health.HealthConnectManager
import com.wearfit.app.data.health.HealthOverview
import com.wearfit.app.data.local.ExerciseCatalogEntity
import com.wearfit.app.data.local.ExerciseTemplateEntity
import com.wearfit.app.data.local.LoggedSetEntity
import com.wearfit.app.data.local.SetType
import com.wearfit.app.data.local.WorkoutPlanEntity
import com.wearfit.app.data.local.WorkoutPlanWithExercises
import com.wearfit.app.data.local.WorkoutSessionEntity
import com.wearfit.app.data.local.WorkoutSessionWithSets
import com.wearfit.app.data.repository.WorkoutRepository
import com.wearfit.app.domain.ExerciseRecordBaseline
import com.wearfit.app.domain.OverallProgressSummary
import com.wearfit.app.domain.PersonalRecordBadge
import com.wearfit.app.domain.PrKind
import com.wearfit.app.domain.ProgressCalculator
import com.wearfit.app.timer.RestTimerCompletion
import com.wearfit.app.timer.RestTimerController
import com.wearfit.app.timer.RestTimerState
import com.wearfit.app.ui.components.PickedExerciseConfig
import com.wearfit.app.ui.components.WorkoutSummaryUi
import com.wearfit.app.ui.screens.CoachChatMessage
import com.wearfit.app.ui.screens.CoachUiState
import kotlinx.coroutines.Job
import com.wearfit.app.data.wear.WearActionListenerService
import com.wearfit.app.data.wear.WearSyncManager
import com.wearfit.app.data.wear.nextSet
import com.wearfit.app.data.wear.watchState
import com.wearfit.protocol.Action
import com.wearfit.protocol.WatchAction
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveSetUi(
    val setNumber: Int,
    val setType: SetType = SetType.WORKING,
    val weightInput: String,
    val repsInput: String,
    val completed: Boolean = false,
    val loggedAtMillis: Long = 0L,
    val prKind: PrKind? = null
)

data class ActiveExerciseUi(
    val catalogExerciseId: String?,
    val exerciseName: String,
    val muscleGroup: String,
    val primaryMuscles: Set<String> = emptySet(),
    val secondaryMuscles: Set<String> = emptySet(),
    val instructions: String = "",
    val originalTargetSets: Int = 3,
    val targetReps: String,
    val restSeconds: Int,
    val previousBestHint: String?,
    val previousSets: Map<Int, String> = emptyMap(),
    val baseline: ExerciseRecordBaseline = ExerciseRecordBaseline(),
    val sets: List<ActiveSetUi>
)

data class ActiveWorkoutUi(
    val sessionId: Long,
    val planId: Long?,
    val planName: String,
    val startedAtMillis: Long,
    val exercises: List<ActiveExerciseUi>,
    val notes: String = "",
    val isFinishing: Boolean = false,
    val planWasModified: Boolean = false
)

data class CatalogPickerState(
    val query: String = "",
    val selectedMuscle: String = "",
    val selectedEquipment: String = "",
    val results: List<ExerciseCatalogEntity> = emptyList(),
    val muscles: List<String> = emptyList(),
    val equipments: List<String> = emptyList()
)

class WearFitViewModel(
    private val appContext: Context,
    private val repository: WorkoutRepository,
    val healthConnectManager: HealthConnectManager
) : ViewModel() {

    val plans: StateFlow<List<WorkoutPlanWithExercises>> = repository.plans.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val sessions: StateFlow<List<WorkoutSessionWithSets>> = repository.sessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val overallProgress: StateFlow<OverallProgressSummary> = repository.allCompletedSets
        .map { sets -> ProgressCalculator.buildOverallProgress(sets) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OverallProgressSummary(0, 0, 0.0, emptyList())
        )

    private val _activeWorkout = MutableStateFlow<ActiveWorkoutUi?>(null)
    val activeWorkout: StateFlow<ActiveWorkoutUi?> = _activeWorkout.asStateFlow()

    private val _workoutSummary = MutableStateFlow<WorkoutSummaryUi?>(null)
    val workoutSummary: StateFlow<WorkoutSummaryUi?> = _workoutSummary.asStateFlow()

    private val _catalogState = MutableStateFlow(CatalogPickerState())
    val catalogState: StateFlow<CatalogPickerState> = _catalogState.asStateFlow()

    private val _weightStepKg = MutableStateFlow(repository.getPreferredWeightStepKg())
    val weightStepKg: StateFlow<Double> = _weightStepKg.asStateFlow()

    private val coachService = WorkoutCoachService()
    private var nextCoachMessageId = 1L
    private var coachJob: Job? = null
    private var allPersonas: List<CoachPersona> = emptyList()

    private val _coachState = MutableStateFlow(
        CoachUiState(
            userProfile = repository.getUserTrainingProfile(),
            proxyUrl = repository.getCoachProxyUrl(),
            deviceId = repository.getOrCreateCoachDeviceId(),
            apiKey = repository.getCoachApiKey(),
            modelId = repository.getCoachModelId()
        )
    )
    val coachState: StateFlow<CoachUiState> = _coachState.asStateFlow()

    val restTimer: StateFlow<RestTimerState> = RestTimerController.state
    val restTimerCompletion: StateFlow<RestTimerCompletion> = RestTimerController.completion

    private val _healthOverview = MutableStateFlow(HealthOverview())
    val healthOverview: StateFlow<HealthOverview> = _healthOverview.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var persistDraftJob: Job? = null
    private var catalogSearchJob: Job? = null
    private var pendingPlanUpdateExercises: Pair<Long, List<ExerciseTemplateEntity>>? = null

    private val _showOnboardingTutorial = MutableStateFlow(false)
    val showOnboardingTutorial = _showOnboardingTutorial.asStateFlow()

    fun dismissOnboardingTutorial() {
        repository.setOnboardingTutorialSeen(true)
        _showOnboardingTutorial.update { false }
    }

    fun replayOnboardingTutorial() {
        _showOnboardingTutorial.update { true }
    }

    fun loadStarterPlans() {
        viewModelScope.launch { repository.loadDefaultStarterPlans() }
    }

    private val watchFocus = MutableStateFlow(0)
    private val _liveBpm = MutableStateFlow<Int?>(null)
    val liveBpm = _liveBpm.asStateFlow()
    private var bpmExpiry: Job? = null

    fun watchExerciseChanged(index: Int) {
        watchFocus.value = index
    }

    private fun onWatchAction(message: WatchAction) {
        val workout = activeWorkout.value?.takeUnless { it.isFinishing } ?: return
        val focus = watchFocus.value
        if (message.setId != workout.watchState(restTimer.value.endTimeMillis, focus).setId) return
        when (message.action) {
            Action.LIVE_BPM -> {
                _liveBpm.value = message.bpm
                bpmExpiry?.cancel()
                bpmExpiry = viewModelScope.launch {
                    delay(15_000)
                    _liveBpm.value = null
                }
            }
            Action.SKIP_REST -> stopRestTimer()
            Action.ADD_REST_30S -> adjustRestTimer(30)
            else -> {
                val (exercise, set) = workout.nextSet(focus) ?: return
                if (message.action == Action.COMPLETE_SET) {
                    toggleSetCompleted(exercise, set)
                } else {
                    val weight = workout.exercises[exercise].sets[set].weightInput.toDoubleOrNull() ?: 0.0
                    val delta = if (message.action == Action.ADJUST_WEIGHT_PLUS) 2.5 else -2.5
                    updateSetWeight(exercise, set, formatWeight((weight + delta).coerceAtLeast(0.0)))
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            WearActionListenerService.actions.collect(::onWatchAction)
        }
        viewModelScope.launch {
            if (repository.plans.first().isEmpty() && !repository.hasSeenOnboardingTutorial()) {
                replayOnboardingTutorial()
            }
        }
        viewModelScope.launch {
            repository.ensureCatalogLoaded()
            loadCoachPersonasAndSuggestions()
            loadCatalogFilters()
            refreshCatalogResults()
            restoreActiveSessionIfPresent()
            launch {
                val sync = WearSyncManager(appContext)
                combine(activeWorkout, restTimer.map { it.endTimeMillis }.distinctUntilChanged(), watchFocus) {
                    workout, end, focus -> workout.watchState(end, focus)
                }.distinctUntilChanged().conflate().collect(sync::push)
            }
            refreshHealthOverview()
            autoSyncRecentSessions()
        }
    }

    private suspend fun loadCoachPersonasAndSuggestions() {
        allPersonas = repository.loadCoachPersonas()
        rotateCoachSuggestions()
    }

    fun rotateCoachSuggestions() {
        if (allPersonas.isEmpty()) return
        val picks = CoachPersonaCatalog.pickDynamicSuggestions(
            personas = allPersonas,
            count = 10,
            seed = System.nanoTime()
        )
        _coachState.update { state ->
            state.copy(
                quickSuggestions = picks.map { it.name },
                rotatingHints = picks.map { it.promptHint }
            )
        }
    }

    private suspend fun loadCatalogFilters() {
        val muscles = repository.getCatalogMuscles()
        val equipments = repository.getCatalogEquipments()
        _catalogState.update { it.copy(muscles = muscles, equipments = equipments) }
    }

    private fun refreshCatalogResults() {
        catalogSearchJob?.cancel()
        catalogSearchJob = viewModelScope.launch {
            val state = _catalogState.value
            val results = repository.searchCatalog(
                query = state.query,
                muscle = state.selectedMuscle,
                equipment = state.selectedEquipment
            )
            _catalogState.update { it.copy(results = results) }
        }
    }

    fun updateCatalogQuery(query: String) {
        _catalogState.update { it.copy(query = query) }
        refreshCatalogResults()
    }

    fun updateCatalogMuscle(muscle: String) {
        _catalogState.update { it.copy(selectedMuscle = muscle) }
        refreshCatalogResults()
    }

    fun updateCatalogEquipment(equipment: String) {
        _catalogState.update { it.copy(selectedEquipment = equipment) }
        refreshCatalogResults()
    }

    fun resetCatalogFilters() {
        _catalogState.update { it.copy(query = "", selectedMuscle = "", selectedEquipment = "") }
        refreshCatalogResults()
    }

    private suspend fun restoreActiveSessionIfPresent() {
        val active = repository.getActiveSession() ?: return
        val planTemplates = active.session.planId?.let { planId ->
            repository.getPlanWithExercises(planId)?.sortedExercises.orEmpty()
        }.orEmpty()
        val templatesByKey = planTemplates.associateBy { it.catalogExerciseId ?: it.name.lowercase() }

        val groupedSets = active.sets.groupBy { it.catalogExerciseId ?: it.exerciseName.lowercase() }
        val exercisesUi = groupedSets.values.map { loggedSets ->
            val first = loggedSets.first()
            val key = first.catalogExerciseId ?: first.exerciseName.lowercase()
            val template = templatesByKey[key]
            val history = repository.getCompletedHistoryForExercise(first.catalogExerciseId, first.exerciseName)
                .map { it.set }
            val baseline = ProgressCalculator.computeBaseline(history)
            val lastSessionSets = repository.getLastSessionSetsForExercise(first.catalogExerciseId, first.exerciseName)
            val hint = buildPreviousBestHint(lastSessionSets)

            ActiveExerciseUi(
                catalogExerciseId = first.catalogExerciseId,
                exerciseName = first.exerciseName,
                muscleGroup = template?.muscleGroup.orEmpty(),
                originalTargetSets = template?.targetSets ?: loggedSets.size.coerceIn(1, 15),
                targetReps = template?.targetReps ?: "8-12",
                restSeconds = template?.restSeconds ?: 90,
                previousBestHint = hint,
                previousSets = previousSetLabels(lastSessionSets),
                baseline = baseline,
                sets = loggedSets.sortedBy { it.setNumber }.map { set ->
                    ActiveSetUi(
                        setNumber = set.setNumber,
                        setType = set.setType,
                        weightInput = if (set.weightKg == 0.0 && !set.completed) "" else formatWeight(set.weightKg),
                        repsInput = if (set.reps == 0 && !set.completed) "" else set.reps.toString(),
                        completed = set.completed,
                        loggedAtMillis = set.loggedAt,
                        prKind = if (set.completed) {
                            ProgressCalculator.detectPrKind(set.weightKg, set.reps, set.setType, baseline)
                        } else null
                    )
                }
            )
        }

        _activeWorkout.value = ActiveWorkoutUi(
            sessionId = active.session.id,
            planId = active.session.planId,
            planName = active.session.planName,
            startedAtMillis = active.session.startedAt,
            exercises = exercisesUi,
            notes = active.session.notes
        )
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun setWeightStepKg(stepKg: Double) {
        if (stepKg !in listOf(1.0, 2.5, 5.0)) return
        _weightStepKg.value = stepKg
        repository.setPreferredWeightStepKg(stepKg)
    }

    fun updateCoachSettings(proxyUrl: String, apiKey: String, modelId: String) {
        val cleanModel = modelId.trim().ifBlank { WorkoutCoachService.DEFAULT_FREE_MODEL }
        repository.setCoachProxyUrl(proxyUrl)
        val endpoint = repository.getCoachProxyUrl()
        repository.setCoachApiKey(apiKey)
        repository.setCoachModelId(cleanModel)
        _coachState.update { it.copy(proxyUrl = endpoint, apiKey = apiKey.trim(), modelId = cleanModel) }
        _snackbarMessage.value = "Configuração do Coach salva."
    }

    private var profileRevision = 0

    fun clearUserTrainingProfile() {
        profileRevision++
        repository.clearUserTrainingProfile()
        _coachState.update { it.copy(userProfile = UserTrainingProfile()) }
    }

    private fun mergeProfile(update: UserTrainingProfile) {
        val merged = _coachState.value.userProfile.mergedWith(update)
        if (merged == _coachState.value.userProfile) return
        repository.saveUserTrainingProfile(merged)
        _coachState.update { it.copy(userProfile = merged) }
    }

    fun clearCoachChat() {
        coachJob?.cancel()
        _coachState.update { it.copy(messages = emptyList(), isLoading = false, reveal = null) }
    }

    fun finishCoachReveal(messageId: Long) {
        if (_coachState.value.reveal?.messageId != messageId) return
        coachJob?.cancel()
        _coachState.update { it.copy(reveal = null) }
    }

    fun sendCoachPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _coachState.value.isLoading) return

        val revision = profileRevision
        val cues = WorkoutCoachParser.extractProfileFromUserText(prompt)
        mergeProfile(cues)
        val previousMessages = _coachState.value.messages
        val historyTurns = previousMessages.map { CoachTurn(isUser = it.isUser, text = it.text) }
        val lastSplit = previousMessages.lastOrNull { it.split != null }?.split

        val userMsg = CoachChatMessage(id = nextCoachMessageId++, isUser = true, text = prompt)
        coachJob?.cancel()
        _coachState.update { it.copy(messages = it.messages + userMsg, isLoading = true, reveal = null) }

        coachJob = viewModelScope.launch {
            val startedAt = System.nanoTime()
            val current = _coachState.value
            val currentUserPlans = plans.value
            var response = coachService.requestConversationTurn(
                prompt = prompt,
                history = historyTurns,
                userPlans = currentUserPlans,
                personas = allPersonas,
                lastSuggestedSplit = lastSplit,
                proxyUrl = current.proxyUrl,
                deviceId = current.deviceId,
                apiKey = current.apiKey,
                modelId = current.modelId,
                userProfile = current.userProfile
            )
            if (revision == profileRevision) response.profileUpdate?.let(::mergeProfile)

            // Fallback smart builder when user asks for a specific muscle without matching a persona
            if (response.split == null && cues.limitations == null) {
                val muscleKey = WorkoutCoachParser.detectPrimaryMuscleFilter(prompt)
                if (muscleKey != null) {
                    val catalogMatches = repository.searchCatalog(muscle = muscleKey).take(5)
                    if (catalogMatches.isNotEmpty()) {
                        val muscleLabel = ExerciseCatalogFormatter.formatMuscleLabel(muscleKey)
                        val dayPlan = CoachSuggestedPlan(
                            dayLabel = "Dia 1",
                            planName = "Treino de $muscleLabel",
                            description = "Foco em $muscleLabel",
                            exercises = catalogMatches.map { ex ->
                                CoachSuggestedExercise(
                                    name = ex.name,
                                    muscleGroup = muscleLabel,
                                    sets = 4,
                                    reps = "8-12",
                                    restSeconds = 75
                                )
                            }
                        )
                        val split = CoachWorkoutSplit(
                            splitName = "Foco em $muscleLabel",
                            summary = "Exercícios selecionados do catálogo",
                            days = listOf(dayPlan)
                        )
                        val cmp = CoachSplitComparator.compare(currentUserPlans, split)
                        response = response.copy(
                            reply = response.reply + "\n\nMontei um treino focado em $muscleLabel para você. Se quiser, posso expandir isso para uma carteira semanal completa de 4 ou 5 dias!",
                            split = split.copy(comparison = cmp)
                        )
                    }
                }
            }

            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            delay(remainingThinkingMs(elapsedMs))
            val coachMsg = CoachChatMessage(
                id = nextCoachMessageId++,
                isUser = false,
                text = response.reply,
                split = response.split
            )
            val reveal = CoachReveal(coachMsg.id)
            _coachState.update {
                it.copy(messages = it.messages + coachMsg, isLoading = false, reveal = reveal)
            }
            reveal.play(coachMsg.text)
            _coachState.update { it.copy(reveal = null) }
        }
    }

    fun applyCoachSplit(split: CoachWorkoutSplit, replaceExisting: Boolean) {
        if (split.days.isEmpty()) return
        viewModelScope.launch {
            if (replaceExisting) {
                repository.deleteAllPlans()
            }
            for (day in split.days) {
                insertCoachPlanDay(day)
            }
            _snackbarMessage.value = if (replaceExisting) {
                "Carteira atualizada (${split.days.size} dias)!"
            } else {
                "${split.days.size} fichas adicionadas em Hoje!"
            }
        }
    }

    fun startCoachDay(day: CoachSuggestedPlan) {
        viewModelScope.launch {
            val planId = insertCoachPlanDay(day)
            val fullPlan = repository.getPlanWithExercises(planId)
            if (fullPlan != null) {
                startWorkout(fullPlan)
            }
        }
    }

    private suspend fun insertCoachPlanDay(day: CoachSuggestedPlan): Long {
        val planId = repository.createPlan(day.planName, day.description)
        for (ex in day.exercises) {
            val matched = repository.searchCatalog(query = ex.name).firstOrNull()
            repository.addExercise(
                planId = planId,
                catalogExerciseId = matched?.id,
                name = matched?.name ?: ex.name,
                muscleGroup = ex.muscleGroup.ifBlank {
                    matched?.primaryMuscle?.let(ExerciseCatalogFormatter::formatMuscleLabel).orEmpty()
                },
                targetSets = ex.sets,
                targetReps = ex.reps,
                restSeconds = ex.restSeconds
            )
        }
        return planId
    }

    fun refreshHealthOverview() {
        viewModelScope.launch {
            _healthOverview.value = healthConnectManager.loadOverview()
        }
    }

    fun autoSyncRecentSessions() {
        viewModelScope.launch {
            val overview = healthConnectManager.loadOverview()
            _healthOverview.value = overview
            if (!overview.hasAnyPermission) return@launch

            val threeDaysAgo = System.currentTimeMillis() - 3 * 86_400_000L
            val pending = repository.getRecentSessionsMissingHealthMetrics(threeDaysAgo)
            for (session in pending) {
                val endedAt = session.endedAt ?: continue
                val metrics = healthConnectManager.readWorkoutMetrics(session.startedAt, endedAt)
                if (metrics.linkedHealthSessionId != null ||
                    metrics.avgHeartRateBpm != null ||
                    metrics.maxHeartRateBpm != null ||
                    metrics.activeCaloriesKcal != null
                ) {
                    repository.updateSessionHealthMetrics(
                        session = session,
                        linkedHealthSessionId = metrics.linkedHealthSessionId,
                        avgHeartRateBpm = metrics.avgHeartRateBpm,
                        maxHeartRateBpm = metrics.maxHeartRateBpm,
                        activeCaloriesKcal = metrics.activeCaloriesKcal
                    )
                }
            }
        }
    }

    // --- Plans & Templates ---

    fun createPlan(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlan(name, description)
            _snackbarMessage.value = "Ficha \"${name.trim()}\" criada."
        }
    }

    fun updatePlan(plan: WorkoutPlanEntity, name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updatePlan(plan, name, description)
            _snackbarMessage.value = "Ficha atualizada."
        }
    }

    fun deletePlan(plan: WorkoutPlanEntity) {
        viewModelScope.launch {
            repository.deletePlan(plan)
            _snackbarMessage.value = "Ficha removida."
        }
    }

    fun addExerciseToPlan(planId: Long, config: PickedExerciseConfig) {
        if (config.name.isBlank()) return
        viewModelScope.launch {
            repository.addExercise(
                planId = planId,
                catalogExerciseId = config.catalogExerciseId,
                name = config.name,
                muscleGroup = config.muscleGroup,
                targetSets = config.targetSets,
                targetReps = config.targetReps,
                restSeconds = config.restSeconds
            )
            _snackbarMessage.value = "Exercício adicionado à ficha."
        }
    }

    fun updateExerciseTemplate(
        exercise: ExerciseTemplateEntity,
        targetSets: Int,
        targetReps: String,
        restSeconds: Int
    ) {
        viewModelScope.launch {
            repository.updateExercise(exercise, targetSets, targetReps, restSeconds)
            _snackbarMessage.value = "Exercício atualizado."
        }
    }

    fun moveExercise(exercises: List<ExerciseTemplateEntity>, index: Int, direction: Int) {
        val targetIndex = index + direction
        if (index !in exercises.indices || targetIndex !in exercises.indices) return
        viewModelScope.launch {
            repository.swapExerciseOrder(exercises[index], exercises[targetIndex])
        }
    }

    fun deleteExercise(exercise: ExerciseTemplateEntity) {
        viewModelScope.launch {
            repository.deleteExercise(exercise)
            _snackbarMessage.value = "Exercício removido."
        }
    }

    // --- Active Workout ---

    fun startWorkout(planWithExercises: WorkoutPlanWithExercises) {
        if (_activeWorkout.value != null) return
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val exercisesUi = planWithExercises.sortedExercises.map { template ->
                buildActiveExerciseUi(
                    catalogExerciseId = template.catalogExerciseId,
                    name = template.name,
                    muscleGroup = template.muscleGroup,
                    targetSets = template.targetSets,
                    targetReps = template.targetReps,
                    restSeconds = template.restSeconds
                )
            }

            val draftSets = exercisesUi.toLoggedSets(sessionId = 0L, fallbackTimestamp = startedAt)
            val sessionId = repository.createDraftSession(
                planId = planWithExercises.plan.id,
                planName = planWithExercises.plan.name,
                startedAt = startedAt,
                initialSets = draftSets
            )

            _activeWorkout.value = ActiveWorkoutUi(
                sessionId = sessionId,
                planId = planWithExercises.plan.id,
                planName = planWithExercises.plan.name,
                startedAtMillis = startedAt,
                exercises = exercisesUi
            )
        }
    }

    fun startFreeWorkout() {
        if (_activeWorkout.value != null) return
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val sessionId = repository.createDraftSession(
                planId = null,
                planName = "Treino Livre",
                startedAt = startedAt,
                initialSets = emptyList()
            )
            _activeWorkout.value = ActiveWorkoutUi(
                sessionId = sessionId,
                planId = null,
                planName = "Treino Livre",
                startedAtMillis = startedAt,
                exercises = emptyList()
            )
        }
    }

    fun addExerciseToActiveWorkout(config: PickedExerciseConfig) {
        val current = _activeWorkout.value ?: return
        viewModelScope.launch {
            val newExercise = buildActiveExerciseUi(
                catalogExerciseId = config.catalogExerciseId,
                name = config.name,
                muscleGroup = config.muscleGroup,
                targetSets = config.targetSets,
                targetReps = config.targetReps,
                restSeconds = config.restSeconds
            )
            _activeWorkout.update { active ->
                active ?: return@update null
                active.copy(
                    exercises = active.exercises + newExercise,
                    planWasModified = active.planWasModified || active.planId != null
                )
            }
            schedulePersistDraft(immediate = true)
        }
    }

    fun replaceActiveExercise(exerciseIndex: Int, config: PickedExerciseConfig) {
        val current = _activeWorkout.value ?: return
        if (exerciseIndex !in current.exercises.indices) return
        viewModelScope.launch {
            val existing = current.exercises[exerciseIndex]
            val replacement = buildActiveExerciseUi(
                catalogExerciseId = config.catalogExerciseId,
                name = config.name,
                muscleGroup = config.muscleGroup,
                targetSets = existing.originalTargetSets,
                targetReps = config.targetReps,
                restSeconds = config.restSeconds
            )
            _activeWorkout.update { active ->
                active ?: return@update null
                if (exerciseIndex !in active.exercises.indices) return@update active
                val updated = active.exercises.toMutableList()
                updated[exerciseIndex] = replacement
                active.copy(
                    exercises = updated,
                    planWasModified = active.planWasModified || active.planId != null
                )
            }
            schedulePersistDraft(immediate = true)
        }
    }

    fun removeActiveExercise(exerciseIndex: Int) {
        _activeWorkout.update { active ->
            active ?: return@update null
            if (exerciseIndex !in active.exercises.indices) return@update active
            val updated = active.exercises.toMutableList().apply { removeAt(exerciseIndex) }
            active.copy(
                exercises = updated,
                planWasModified = active.planWasModified || active.planId != null
            )
        }
        schedulePersistDraft(immediate = true)
    }

    private suspend fun buildActiveExerciseUi(
        catalogExerciseId: String?,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetReps: String,
        restSeconds: Int
    ): ActiveExerciseUi {
        val lastSets = repository.getLastSessionSetsForExercise(catalogExerciseId, name)
        val historySets = repository.getCompletedHistoryForExercise(catalogExerciseId, name).map { it.set }
        val catalogEntry = catalogExerciseId?.let { repository.getCatalogExerciseById(it) }
            ?: repository.searchCatalog(query = name).firstOrNull()
        val primarySet = buildSet {
            val catalogMuscle = catalogEntry?.primaryMuscle
            if (!catalogMuscle.isNullOrBlank()) add(catalogMuscle)
            else if (muscleGroup.isNotBlank()) add(muscleGroup)
        }
        val secondarySet = catalogEntry?.secondaryMuscles
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
        val baseline = ProgressCalculator.computeBaseline(historySets)
        val fallbackReps = targetReps.substringBefore("-").filter { it.isDigit() }.ifEmpty { "10" }

        val setsUi = (1..targetSets.coerceIn(1, 15)).map { number ->
            val prevSet = lastSets.getOrNull(number - 1) ?: lastSets.lastOrNull()
            ActiveSetUi(
                setNumber = number,
                setType = prevSet?.setType ?: SetType.WORKING,
                weightInput = prevSet?.weightKg?.let { formatWeight(it) } ?: "",
                repsInput = prevSet?.reps?.takeIf { it > 0 }?.toString() ?: fallbackReps,
                completed = false,
                loggedAtMillis = 0L
            )
        }

        return ActiveExerciseUi(
            catalogExerciseId = catalogExerciseId ?: catalogEntry?.id,
            exerciseName = name,
            muscleGroup = muscleGroup,
            primaryMuscles = primarySet,
            secondaryMuscles = secondarySet,
            instructions = catalogEntry?.instructions.orEmpty(),
            originalTargetSets = targetSets.coerceIn(1, 15),
            targetReps = targetReps,
            restSeconds = restSeconds,
            previousBestHint = buildPreviousBestHint(lastSets),
            previousSets = previousSetLabels(lastSets),
            baseline = baseline,
            sets = setsUi
        )
    }

    private fun previousSetLabels(sets: List<LoggedSetEntity>) =
        sets.filter { it.completed }.associate {
            it.setNumber to "${formatWeight(it.weightKg).replace('.', ',')} × ${it.reps}"
        }

    private fun buildPreviousBestHint(lastSets: List<LoggedSetEntity>): String? {
        val best = lastSets
            .filter { it.setType != SetType.WARMUP && it.reps > 0 }
            .maxByOrNull { ProgressCalculator.estimate1RmEpley(it.weightKg, it.reps) }
            ?: lastSets.lastOrNull()
            ?: return null
        return "Último: ${formatWeight(best.weightKg)} kg × ${best.reps}"
    }

    fun updateSetWeight(exerciseIndex: Int, setIndex: Int, value: String) {
        val sanitized = sanitizeDecimalInput(value)
        mutateSet(exerciseIndex, setIndex) { set ->
            set.copy(weightInput = sanitized, prKind = null)
        }
        recomputeExercisePrs(exerciseIndex)
        schedulePersistDraft()
    }

    fun stepSetWeight(exerciseIndex: Int, setIndex: Int, deltaMultiplier: Int) {
        val step = _weightStepKg.value * deltaMultiplier
        mutateSet(exerciseIndex, setIndex) { set ->
            val current = set.weightInput.toDoubleOrNull() ?: 0.0
            val next = (current + step).coerceAtLeast(0.0)
            set.copy(weightInput = formatWeight(next), prKind = null)
        }
        recomputeExercisePrs(exerciseIndex)
        schedulePersistDraft()
    }

    fun updateSetReps(exerciseIndex: Int, setIndex: Int, value: String) {
        val sanitized = value.filter { it.isDigit() }.take(3)
        mutateSet(exerciseIndex, setIndex) { set ->
            set.copy(repsInput = sanitized, prKind = null)
        }
        recomputeExercisePrs(exerciseIndex)
        schedulePersistDraft()
    }

    fun cycleSetType(exerciseIndex: Int, setIndex: Int) {
        mutateSet(exerciseIndex, setIndex) { set ->
            set.copy(setType = set.setType.next(), prKind = null)
        }
        recomputeExercisePrs(exerciseIndex)
        schedulePersistDraft(immediate = true)
    }

    fun toggleSetCompleted(exerciseIndex: Int, setIndex: Int) {
        var restToStart: Pair<Int, String>? = null
        val now = System.currentTimeMillis()

        _activeWorkout.update { current ->
            current ?: return@update null
            val exercises = current.exercises.toMutableList()
            val exercise = exercises.getOrNull(exerciseIndex) ?: return@update current
            val sets = exercise.sets.toMutableList()
            val target = sets.getOrNull(setIndex) ?: return@update current
            val nowCompleted = !target.completed
            if (nowCompleted && target.setType != SetType.WARMUP) {
                restToStart = exercise.restSeconds to exercise.exerciseName
            }
            sets[setIndex] = target.copy(
                completed = nowCompleted,
                loggedAtMillis = if (nowCompleted) now else 0L
            )
            exercises[exerciseIndex] = exercise.copy(sets = sets)
            current.copy(exercises = exercises)
        }

        recomputeExercisePrs(exerciseIndex)
        schedulePersistDraft(immediate = true)
        restToStart?.let { (seconds, exName) ->
            RestTimerController.start(appContext, seconds, exName)
        }
    }

    private fun recomputeExercisePrs(exerciseIndex: Int) {
        _activeWorkout.update { current ->
            current ?: return@update null
            val exercises = current.exercises.toMutableList()
            val exercise = exercises.getOrNull(exerciseIndex) ?: return@update current
            var runningBaseline = exercise.baseline
            val updatedSets = exercise.sets.map { set ->
                if (!set.completed) {
                    set.copy(prKind = null)
                } else {
                    val weight = set.weightInput.toDoubleOrNull() ?: 0.0
                    val reps = set.repsInput.toIntOrNull() ?: 0
                    val pr = ProgressCalculator.detectPrKind(weight, reps, set.setType, runningBaseline)
                    if (set.setType != SetType.WARMUP && reps > 0) {
                        val est1Rm = ProgressCalculator.estimate1RmEpley(weight, reps)
                        runningBaseline = runningBaseline.copy(
                            maxWeightKg = maxOf(runningBaseline.maxWeightKg, weight),
                            bestEstimated1RmKg = maxOf(runningBaseline.bestEstimated1RmKg, est1Rm),
                            maxBodyweightReps = if (weight == 0.0) {
                                maxOf(runningBaseline.maxBodyweightReps, reps)
                            } else runningBaseline.maxBodyweightReps
                        )
                    }
                    set.copy(prKind = pr)
                }
            }
            exercises[exerciseIndex] = exercise.copy(sets = updatedSets)
            current.copy(exercises = exercises)
        }
    }

    fun addSetToActiveExercise(exerciseIndex: Int) {
        _activeWorkout.update { current ->
            current ?: return@update null
            val exercises = current.exercises.toMutableList()
            val exercise = exercises.getOrNull(exerciseIndex) ?: return@update current
            val last = exercise.sets.lastOrNull()
            val newSet = ActiveSetUi(
                setNumber = exercise.sets.size + 1,
                setType = SetType.WORKING,
                weightInput = last?.weightInput ?: "",
                repsInput = last?.repsInput ?: "10",
                completed = false,
                loggedAtMillis = 0L
            )
            exercises[exerciseIndex] = exercise.copy(sets = exercise.sets + newSet)
            current.copy(exercises = exercises)
        }
        schedulePersistDraft(immediate = true)
    }

    fun updateActiveWorkoutNotes(notes: String) {
        _activeWorkout.update { it?.copy(notes = notes) }
        schedulePersistDraft()
    }

    private fun mutateSet(
        exerciseIndex: Int,
        setIndex: Int,
        transform: (ActiveSetUi) -> ActiveSetUi
    ) {
        _activeWorkout.update { current ->
            current ?: return@update null
            val exercises = current.exercises.toMutableList()
            val exercise = exercises.getOrNull(exerciseIndex) ?: return@update current
            val sets = exercise.sets.toMutableList()
            val target = sets.getOrNull(setIndex) ?: return@update current
            sets[setIndex] = transform(target)
            exercises[exerciseIndex] = exercise.copy(sets = sets)
            current.copy(exercises = exercises)
        }
    }

    private fun schedulePersistDraft(immediate: Boolean = false) {
        persistDraftJob?.cancel()
        persistDraftJob = viewModelScope.launch {
            if (!immediate) delay(300L)
            val workout = _activeWorkout.value ?: return@launch
            if (workout.isFinishing) return@launch
            val session = WorkoutSessionEntity(
                id = workout.sessionId,
                planId = workout.planId,
                planName = workout.planName,
                startedAt = workout.startedAtMillis,
                endedAt = null,
                notes = workout.notes
            )
            val allSets = workout.exercises.toLoggedSets(
                sessionId = workout.sessionId,
                fallbackTimestamp = workout.startedAtMillis
            )
            repository.persistDraftProgress(session, allSets)
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        RestTimerController.adjust(appContext, deltaSeconds)
    }

    fun stopRestTimer() {
        RestTimerController.stop(appContext)
    }

    fun cancelActiveWorkout() {
        val workout = _activeWorkout.value ?: return
        if (workout.isFinishing) return
        persistDraftJob?.cancel()
        RestTimerController.stop(appContext)
        _activeWorkout.value = null
        viewModelScope.launch {
            repository.discardDraftSession(workout.sessionId)
            _snackbarMessage.value = "Treino descartado."
        }
    }

    fun finishActiveWorkout() {
        val workout = _activeWorkout.value ?: return
        if (workout.isFinishing) return

        _activeWorkout.update { it?.copy(isFinishing = true) }
        persistDraftJob?.cancel()
        RestTimerController.stop(appContext)

        val endedAt = System.currentTimeMillis()
        val durationMin = ((endedAt - workout.startedAtMillis) / 60_000L).coerceAtLeast(1L)

        // Collect PRs hit during this workout, keeping best per (exercise, PrKind)
        val newPrs = workout.exercises.flatMap { exercise ->
            exercise.sets
                .filter { it.completed && it.prKind != null }
                .groupBy { it.prKind!! }
                .mapNotNull { (kind, prSets) ->
                    val bestPrSet = prSets.maxByOrNull { set ->
                        val w = set.weightInput.toDoubleOrNull() ?: 0.0
                        val r = set.repsInput.toIntOrNull() ?: 0
                        when (kind) {
                            PrKind.MAX_WEIGHT -> w * 1000.0 + r
                            PrKind.ESTIMATED_1RM -> ProgressCalculator.estimate1RmEpley(w, r)
                            PrKind.BODYWEIGHT_REPS -> r.toDouble()
                        }
                    } ?: return@mapNotNull null
                    val weight = bestPrSet.weightInput.toDoubleOrNull() ?: 0.0
                    val reps = bestPrSet.repsInput.toIntOrNull() ?: 0
                    PersonalRecordBadge(
                        exerciseName = exercise.exerciseName,
                        weightKg = weight,
                        reps = reps,
                        estimated1RmKg = ProgressCalculator.estimate1RmEpley(weight, reps),
                        kind = kind
                    )
                }
        }

        if (workout.planWasModified && workout.planId != null) {
            pendingPlanUpdateExercises = workout.planId to workout.exercises.mapIndexed { idx, ex ->
                ExerciseTemplateEntity(
                    planId = workout.planId,
                    catalogExerciseId = ex.catalogExerciseId,
                    name = ex.exerciseName,
                    muscleGroup = ex.muscleGroup,
                    targetSets = ex.originalTargetSets.coerceIn(1, 15),
                    targetReps = ex.targetReps,
                    restSeconds = ex.restSeconds,
                    orderIndex = idx
                )
            }
        } else {
            pendingPlanUpdateExercises = null
        }

        viewModelScope.launch {
            val completedSets = workout.exercises.flatMap { exercise ->
                exercise.sets.filter { it.completed }.map { set ->
                    LoggedSetEntity(
                        sessionId = workout.sessionId,
                        catalogExerciseId = exercise.catalogExerciseId,
                        exerciseName = exercise.exerciseName,
                        setNumber = set.setNumber,
                        setType = set.setType,
                        weightKg = set.weightInput.toDoubleOrNull() ?: 0.0,
                        reps = set.repsInput.toIntOrNull() ?: 0,
                        completed = true,
                        loggedAt = if (set.loggedAtMillis > 0L) set.loggedAtMillis else endedAt
                    )
                }
            }

            val completedSession = WorkoutSessionEntity(
                id = workout.sessionId,
                planId = workout.planId,
                planName = workout.planName,
                startedAt = workout.startedAtMillis,
                endedAt = endedAt,
                notes = workout.notes
            )

            // 1) Persist locally in Room FIRST before touching Health Connect
            repository.finishSession(completedSession, completedSets)
            _activeWorkout.value = null

            // 2) Read Watch 4 metrics from Health Connect (read-only, never duplicates sessions)
            val metrics = healthConnectManager.readWorkoutMetrics(
                startedAtMillis = completedSession.startedAt,
                endedAtMillis = endedAt
            )
            if (metrics.linkedHealthSessionId != null ||
                metrics.avgHeartRateBpm != null ||
                metrics.maxHeartRateBpm != null ||
                metrics.activeCaloriesKcal != null
            ) {
                repository.updateSessionHealthMetrics(
                    session = completedSession,
                    linkedHealthSessionId = metrics.linkedHealthSessionId,
                    avgHeartRateBpm = metrics.avgHeartRateBpm,
                    maxHeartRateBpm = metrics.maxHeartRateBpm,
                    activeCaloriesKcal = metrics.activeCaloriesKcal
                )
            }

            val workingVolume = completedSets
                .filter { it.setType != SetType.WARMUP && it.reps > 0 }
                .sumOf { it.weightKg * it.reps }

            _workoutSummary.value = WorkoutSummaryUi(
                sessionId = completedSession.id,
                planId = completedSession.planId,
                planName = completedSession.planName,
                durationMinutes = durationMin,
                completedSetsCount = completedSets.size,
                totalVolumeKg = workingVolume,
                newPrs = newPrs,
                avgHeartRateBpm = metrics.avgHeartRateBpm,
                maxHeartRateBpm = metrics.maxHeartRateBpm,
                activeCaloriesKcal = metrics.activeCaloriesKcal,
                planWasModified = workout.planWasModified && workout.planId != null,
                healthConnectConnected = _healthOverview.value.hasAnyPermission
            )
            refreshHealthOverview()
        }
    }

    fun dismissWorkoutSummary(updatePlanWithChanges: Boolean) {
        val pendingUpdate = pendingPlanUpdateExercises
        pendingPlanUpdateExercises = null
        _workoutSummary.value = null

        if (updatePlanWithChanges && pendingUpdate != null) {
            viewModelScope.launch {
                repository.replacePlanExercises(pendingUpdate.first, pendingUpdate.second)
                _snackbarMessage.value = "Ficha atualizada com as alterações do treino!"
            }
        }
    }

    fun syncSessionHealthMetrics(session: WorkoutSessionEntity) {
        val sessionEnd = session.endedAt ?: return
        viewModelScope.launch {
            val overview = healthConnectManager.loadOverview()
            _healthOverview.value = overview
            if (!overview.hasAnyPermission) {
                _snackbarMessage.value = "Autorize o Health Connect na aba Saúde primeiro."
                return@launch
            }
            val metrics = healthConnectManager.readWorkoutMetrics(session.startedAt, sessionEnd)
            val foundAny = metrics.linkedHealthSessionId != null ||
                metrics.avgHeartRateBpm != null ||
                metrics.maxHeartRateBpm != null ||
                metrics.activeCaloriesKcal != null

            if (foundAny) {
                repository.updateSessionHealthMetrics(
                    session = session,
                    linkedHealthSessionId = metrics.linkedHealthSessionId,
                    avgHeartRateBpm = metrics.avgHeartRateBpm,
                    maxHeartRateBpm = metrics.maxHeartRateBpm,
                    activeCaloriesKcal = metrics.activeCaloriesKcal
                )
                _snackbarMessage.value = "Métricas do Watch 4 atualizadas!"
            } else {
                _snackbarMessage.value = "Nenhum dado do Watch encontrado ainda neste horário. Tente novamente após o Samsung Health sincronizar."
            }
        }
    }

    fun deleteSession(session: WorkoutSessionEntity) {
        viewModelScope.launch {
            repository.deleteSession(session)
            _snackbarMessage.value = "Sessão removida do histórico."
        }
    }

    private fun List<ActiveExerciseUi>.toLoggedSets(
        sessionId: Long,
        fallbackTimestamp: Long
    ): List<LoggedSetEntity> {
        return flatMap { exercise ->
            exercise.sets.map { set ->
                LoggedSetEntity(
                    sessionId = sessionId,
                    catalogExerciseId = exercise.catalogExerciseId,
                    exerciseName = exercise.exerciseName,
                    setNumber = set.setNumber,
                    setType = set.setType,
                    weightKg = set.weightInput.toDoubleOrNull() ?: 0.0,
                    reps = set.repsInput.toIntOrNull() ?: 0,
                    completed = set.completed,
                    loggedAt = if (set.loggedAtMillis > 0L) set.loggedAtMillis else fallbackTimestamp
                )
            }
        }
    }

    private fun sanitizeDecimalInput(raw: String): String {
        val normalized = raw.replace(',', '.')
        var dotSeen = false
        val sb = StringBuilder()
        for (ch in normalized) {
            if (ch.isDigit()) {
                sb.append(ch)
            } else if (ch == '.' && !dotSeen) {
                dotSeen = true
                sb.append(ch)
            }
        }
        return sb.toString().take(6)
    }

    private fun formatWeight(weight: Double): String {
        return if (weight % 1.0 == 0.0) weight.toInt().toString() else "%.1f".format(weight).replace(',', '.')
    }

    class Factory(
        private val appContext: Context,
        private val repository: WorkoutRepository,
        private val healthConnectManager: HealthConnectManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WearFitViewModel(appContext, repository, healthConnectManager) as T
        }
    }
}
