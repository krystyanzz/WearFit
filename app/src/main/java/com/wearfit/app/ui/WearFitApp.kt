package com.wearfit.app.ui

import com.wearfit.app.ui.theme.IvoryPrimary
import com.wearfit.app.ui.theme.GraphiteHairline
import com.wearfit.app.ui.theme.GraphiteBg
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Column
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.wearfit.app.ui.components.OnboardingCoachOverlay
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wearfit.app.ui.components.HealthSheet
import com.wearfit.app.ui.components.WorkoutSummaryDialog
import com.wearfit.app.ui.screens.ActiveWorkoutScreen
import com.wearfit.app.ui.screens.CoachScreen
import com.wearfit.app.ui.screens.HistoryScreen
import com.wearfit.app.ui.screens.PlansScreen
import com.wearfit.app.ui.screens.ProgressScreen
import com.wearfit.app.ui.theme.SportCoral

private enum class WearFitTab(val label: String, val icon: ImageVector) {
    PLANS("Hoje", Icons.Default.FitnessCenter),
    COACH("Coach", Icons.AutoMirrored.Filled.Chat),
    PROGRESS("Evolução", Icons.AutoMirrored.Filled.ShowChart),
    HISTORY("Histórico", Icons.Default.History)
}

@Composable
fun WearFitApp(viewModel: WearFitViewModel) {
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val overallProgress by viewModel.overallProgress.collectAsStateWithLifecycle()
    val activeWorkout by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val workoutSummary by viewModel.workoutSummary.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()
    val weightStepKg by viewModel.weightStepKg.collectAsStateWithLifecycle()
    val restTimer by viewModel.restTimer.collectAsStateWithLifecycle()
    val restTimerCompletion by viewModel.restTimerCompletion.collectAsStateWithLifecycle()
    val healthOverview by viewModel.healthOverview.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(WearFitTab.PLANS) }
    var showHealthSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.refreshHealthOverview()
        viewModel.autoSyncRecentSessions()
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(restTimerCompletion.tick) {
        if (restTimerCompletion.tick > 0L) {
            if (!restTimerCompletion.notifiedByService) {
                vibrateFallback(context)
            }
            snackbarHostState.showSnackbar("Descanso concluído")
        }
    }

    workoutSummary?.let { summary ->
        WorkoutSummaryDialog(
            summary = summary,
            onDismiss = { updatePlan ->
                viewModel.dismissWorkoutSummary(updatePlan)
                selectedTab = WearFitTab.HISTORY
            }
        )
    }

    if (showHealthSheet) {
        HealthSheet(
            overview = healthOverview,
            onRequestPermissions = {
                healthPermissionLauncher.launch(viewModel.healthConnectManager.requiredPermissions)
            },
            onRefresh = {
                viewModel.refreshHealthOverview()
                viewModel.autoSyncRecentSessions()
            },
            onDismiss = { showHealthSheet = false }
        )
    }

    activeWorkout?.let { workout ->
        ActiveWorkoutScreen(
            liveBpm = viewModel.liveBpm.collectAsStateWithLifecycle().value,
            onFocusChanged = viewModel::watchExerciseChanged,
            workout = workout,
            restTimer = restTimer,
            weightStepKg = weightStepKg,
            catalogState = catalogState,
            snackbarHostState = snackbarHostState,
            onCatalogQueryChange = viewModel::updateCatalogQuery,
            onCatalogMuscleSelect = viewModel::updateCatalogMuscle,
            onCatalogEquipmentSelect = viewModel::updateCatalogEquipment,
            onCatalogResetFilters = viewModel::resetCatalogFilters,
            onWeightStepChange = viewModel::setWeightStepKg,
            onUpdateWeight = viewModel::updateSetWeight,
            onStepWeight = viewModel::stepSetWeight,
            onUpdateReps = viewModel::updateSetReps,
            onCycleSetType = viewModel::cycleSetType,
            onToggleSetCompleted = viewModel::toggleSetCompleted,
            onAddSet = viewModel::addSetToActiveExercise,
            onAddExercise = viewModel::addExerciseToActiveWorkout,
            onReplaceExercise = viewModel::replaceActiveExercise,
            onRemoveExercise = viewModel::removeActiveExercise,
            onUpdateNotes = viewModel::updateActiveWorkoutNotes,
            onAdjustRestTimer = viewModel::adjustRestTimer,
            onStopRestTimer = viewModel::stopRestTimer,
            onCancelWorkout = viewModel::cancelActiveWorkout,
            onFinishWorkout = viewModel::finishActiveWorkout
        )
        return
    }

    val showTutorial by viewModel.showOnboardingTutorial.collectAsStateWithLifecycle()
    var coachTabBounds by remember { mutableStateOf<Rect?>(null) }

    Scaffold(
        modifier = if (showTutorial) Modifier.clearAndSetSemantics { } else Modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = GraphiteHairline)
                NavigationBar(
                    containerColor = GraphiteBg,
                    tonalElevation = 0.dp
                ) {
                    WearFitTab.entries.forEach { tab ->
                        NavigationBarItem(
                            modifier = if (tab == WearFitTab.COACH) {
                                Modifier.onGloballyPositioned { coachTabBounds = it.boundsInRoot() }
                            } else Modifier,
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SportCoral,
                                selectedTextColor = IvoryPrimary,
                                indicatorColor = SportCoral.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (selectedTab) {
                WearFitTab.PLANS -> PlansScreen(
                    plans = plans,
                    healthOverview = healthOverview,
                    progressSummary = overallProgress,
                    catalogState = catalogState,
                    onOpenHealthSheet = { showHealthSheet = true },
                    onReplayTutorial = viewModel::replayOnboardingTutorial,
                    onLoadStarterPlans = viewModel::loadStarterPlans,
                    onOpenCoach = { selectedTab = WearFitTab.COACH },
                    onCatalogQueryChange = viewModel::updateCatalogQuery,
                    onCatalogMuscleSelect = viewModel::updateCatalogMuscle,
                    onCatalogEquipmentSelect = viewModel::updateCatalogEquipment,
                    onCatalogResetFilters = viewModel::resetCatalogFilters,
                    onStartWorkout = viewModel::startWorkout,
                    onStartFreeWorkout = viewModel::startFreeWorkout,
                    onCreatePlan = viewModel::createPlan,
                    onUpdatePlan = viewModel::updatePlan,
                    onDeletePlan = viewModel::deletePlan,
                    onAddExercise = viewModel::addExerciseToPlan,
                    onUpdateExercise = viewModel::updateExerciseTemplate,
                    onMoveExercise = viewModel::moveExercise,
                    onDeleteExercise = viewModel::deleteExercise
                )

                WearFitTab.COACH -> CoachScreen(
                    state = coachState,
                    userPlansCount = plans.size,
                    onClearProfile = viewModel::clearUserTrainingProfile,
                    onClearChat = viewModel::clearCoachChat,
                    onFinishReveal = viewModel::finishCoachReveal,
                    onSendPrompt = viewModel::sendCoachPrompt,
                    onRotateSuggestions = viewModel::rotateCoachSuggestions,
                    onApplySplit = viewModel::applyCoachSplit,
                    onStartDay = viewModel::startCoachDay,
                    onSaveSettings = viewModel::updateCoachSettings
                )

                WearFitTab.PROGRESS -> ProgressScreen(
                    summary = overallProgress,
                    onGoToPlans = { selectedTab = WearFitTab.PLANS }
                )

                WearFitTab.HISTORY -> HistoryScreen(
                    onGoToPlans = { selectedTab = WearFitTab.PLANS },
                    sessions = sessions,
                    onAutoSync = viewModel::autoSyncRecentSessions,
                    onSyncSession = viewModel::syncSessionHealthMetrics,
                    onDeleteSession = viewModel::deleteSession
                )
            }
        }
    }

    if (showTutorial) {
        OnboardingCoachOverlay(
            coachTabBounds = coachTabBounds,
            onDismiss = viewModel::dismissOnboardingTutorial,
            onOpenCoach = {
                viewModel.dismissOnboardingTutorial()
                selectedTab = WearFitTab.COACH
            }
        )
    }
}

private fun vibrateFallback(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        val pattern = longArrayOf(0, 250, 120, 250)
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    } catch (_: SecurityException) {
        // Ignore if vibration permission is unavailable
    }
}
