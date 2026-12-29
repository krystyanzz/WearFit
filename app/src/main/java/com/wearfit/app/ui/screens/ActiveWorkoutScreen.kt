package com.wearfit.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.wearfit.app.data.local.SetType
import com.wearfit.app.timer.RestTimerState
import com.wearfit.app.ui.ActiveExerciseUi
import com.wearfit.app.ui.ActiveWorkoutUi
import com.wearfit.app.ui.CatalogPickerState
import com.wearfit.app.ui.components.ExerciseMotionPlayer
import com.wearfit.app.ui.components.ExercisePickerSheet
import com.wearfit.app.ui.components.PickedExerciseConfig
import com.wearfit.app.ui.theme.GraphiteOutline
import com.wearfit.app.ui.theme.SecondarySteel
import com.wearfit.app.ui.theme.SportCoral
import kotlinx.coroutines.delay

private enum class ActivePickerMode { ADD, REPLACE }
private enum class WorkoutViewMode { FOCUS, LIST }

private val weightStepOptions = listOf(1.0, 2.5, 5.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    liveBpm: Int?,
    onFocusChanged: (Int) -> Unit,
    workout: ActiveWorkoutUi,
    restTimer: RestTimerState,
    weightStepKg: Double,
    catalogState: CatalogPickerState,
    snackbarHostState: SnackbarHostState,
    onCatalogQueryChange: (String) -> Unit,
    onCatalogMuscleSelect: (String) -> Unit,
    onCatalogEquipmentSelect: (String) -> Unit,
    onCatalogResetFilters: () -> Unit,
    onWeightStepChange: (Double) -> Unit,
    onUpdateWeight: (exerciseIndex: Int, setIndex: Int, value: String) -> Unit,
    onStepWeight: (exerciseIndex: Int, setIndex: Int, deltaMultiplier: Int) -> Unit,
    onUpdateReps: (exerciseIndex: Int, setIndex: Int, value: String) -> Unit,
    onCycleSetType: (exerciseIndex: Int, setIndex: Int) -> Unit,
    onToggleSetCompleted: (exerciseIndex: Int, setIndex: Int) -> Unit,
    onAddSet: (exerciseIndex: Int) -> Unit,
    onAddExercise: (PickedExerciseConfig) -> Unit,
    onReplaceExercise: (exerciseIndex: Int, config: PickedExerciseConfig) -> Unit,
    onRemoveExercise: (exerciseIndex: Int) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onStopRestTimer: () -> Unit,
    onCancelWorkout: () -> Unit,
    onFinishWorkout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var keepScreenOn by rememberSaveable { mutableStateOf(true) }
    var viewMode by rememberSaveable { mutableStateOf(WorkoutViewMode.FOCUS) }
    var focusedIndex by rememberSaveable { mutableIntStateOf(0) }
    var elapsedSeconds by remember(workout.startedAtMillis) {
        mutableLongStateOf(((System.currentTimeMillis() - workout.startedAtMillis) / 1000L).coerceAtLeast(0L))
    }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showEmptyFinishDialog by rememberSaveable { mutableStateOf(false) }
    var pickerMode by rememberSaveable { mutableStateOf<ActivePickerMode?>(null) }
    var replaceTargetIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var howToExercise by remember { mutableStateOf<ActiveExerciseUi?>(null) }

    val safeFocusedIndex = if (workout.exercises.isEmpty()) 0
    else focusedIndex.coerceIn(0, workout.exercises.lastIndex)

    val haptic = LocalHapticFeedback.current
    var pendingAdvance by remember(workout.startedAtMillis, viewMode, safeFocusedIndex) {
        mutableStateOf<Int?>(null)
    }
    val focused = workout.exercises.getOrNull(safeFocusedIndex)
    LaunchedEffect(safeFocusedIndex, viewMode) {
        onFocusChanged(if (viewMode == WorkoutViewMode.FOCUS) safeFocusedIndex else 0)
    }
    val focusComplete = focused != null && focused.sets.isNotEmpty() && focused.sets.all { it.completed }
    val latestExercises by androidx.compose.runtime.rememberUpdatedState(workout.exercises)
    LaunchedEffect(pendingAdvance, focusComplete, focused?.exerciseName, viewMode, safeFocusedIndex) {
        if (pendingAdvance != safeFocusedIndex || !focusComplete || viewMode != WorkoutViewMode.FOCUS) {
            return@LaunchedEffect
        }
        delay(550)
        if (pendingAdvance != safeFocusedIndex) return@LaunchedEffect
        val exercises = latestExercises
        pendingAdvance = null
        for (offset in 1 until exercises.size) {
            val next = (safeFocusedIndex + offset) % exercises.size
            if (exercises[next].sets.any { !it.completed }) {
                focusedIndex = next
                break
            }
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(context, keepScreenOn) {
        val window = (context as? ComponentActivity)?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    BackHandler(enabled = !workout.isFinishing) { showDiscardDialog = true }

    LaunchedEffect(workout.startedAtMillis) {
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - workout.startedAtMillis) / 1000L).coerceAtLeast(0L)
            delay(1_000L)
        }
    }

    val completedSets = workout.exercises.sumOf { ex -> ex.sets.count { it.completed } }
    val totalSets = workout.exercises.sumOf { it.sets.size }

    fun handleFinishRequest() {
        if (completedSets == 0) showEmptyFinishDialog = true else onFinishWorkout()
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = formatDuration(elapsedSeconds),
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = (liveBpm?.let { "$it bpm • " } ?: "") +
                                "${workout.planName} • $completedSets/$totalSets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showDiscardDialog = true }) {
                        Icon(Icons.Default.Close, contentDescription = "Descartar")
                    }
                },
                actions = {
                    IconButton(onClick = { keepScreenOn = !keepScreenOn }) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = "Tela ligada",
                            tint = if (keepScreenOn) SportCoral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { handleFinishRequest() },
                        enabled = !workout.isFinishing,
                        shape = RoundedCornerShape(99.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Text(if (workout.isFinishing) "..." else "Finalizar", fontWeight = FontWeight.Bold)
                    }
                }
            )
        },
        bottomBar = {
            if (restTimer.isRunning) {
                FloatingRestBar(
                    restTimer = restTimer,
                    onAdjust = onAdjustRestTimer,
                    onSkip = onStopRestTimer
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode toggle (Focus vs List) + Weight step pills
            item(key = "controls_bar", contentType = "controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = viewMode == WorkoutViewMode.FOCUS,
                            onClick = { viewMode = WorkoutViewMode.FOCUS },
                            label = { Text("Foco", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = viewMode == WorkoutViewMode.LIST,
                            onClick = { viewMode = WorkoutViewMode.LIST },
                            label = { Text("Lista", style = MaterialTheme.typography.labelSmall) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        weightStepOptions.forEach { step ->
                            val label = if (step % 1.0 == 0.0) "±${step.toInt()}" else "±$step"
                            FilterChip(
                                selected = weightStepKg == step,
                                onClick = { onWeightStepChange(step) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            if (workout.exercises.isEmpty()) {
                item(key = "empty_workout", contentType = "empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Sem exercícios", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = {
                                    onCatalogResetFilters()
                                    replaceTargetIndex = null
                                    pickerMode = ActivePickerMode.ADD
                                }
                            ) { Text("Adicionar exercício") }
                        }
                    }
                }
            } else if (viewMode == WorkoutViewMode.FOCUS) {

                // Focus navigation header (1 / 6)
                item(key = "focus_nav", contentType = "focus_nav") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { focusedIndex = (safeFocusedIndex - 1).coerceAtLeast(0) },
                            enabled = safeFocusedIndex > 0
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Anterior")
                        }
                        Text(
                            text = "Exercício ${safeFocusedIndex + 1} de ${workout.exercises.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = { focusedIndex = (safeFocusedIndex + 1).coerceAtMost(workout.exercises.lastIndex) },
                            enabled = safeFocusedIndex < workout.exercises.lastIndex
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo")
                        }
                    }
                }

                if (totalSets > 0 && completedSets == totalSets) {
                    item(key = "completed", contentType = "completed") {
                        Surface(
                            color = SportCoral.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SportCoral.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Todos os exercícios concluídos",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Button(
                                    onClick = ::handleFinishRequest,
                                    enabled = !workout.isFinishing,
                                    shape = RoundedCornerShape(99.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = SportCoral
                                    )
                                ) { Text("Finalizar", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
                item(key = "focus", contentType = "focus") {
                    AnimatedContent(
                        targetState = safeFocusedIndex,
                        transitionSpec = {
                            val direction = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(220)) { direction * it } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(220)) { -direction * it } + fadeOut(tween(220)))
                        },
                        label = "focusedExercise"
                    ) { index ->
                        val activeEx = workout.exercises.getOrNull(index) ?: return@AnimatedContent
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ExerciseMotionPlayer(
                                exerciseName = activeEx.exerciseName,
                                muscleGroup = activeEx.muscleGroup,
                                primaryMuscles = activeEx.primaryMuscles,
                                secondaryMuscles = activeEx.secondaryMuscles
                            )
                            CleanActiveExerciseCard(
                                exercise = activeEx,
                                weightStepKg = weightStepKg,
                                onUpdateWeight = { s, v -> onUpdateWeight(index, s, v) },
                                onStepWeight = { s, dir -> onStepWeight(index, s, dir) },
                                onUpdateReps = { s, v -> onUpdateReps(index, s, v) },
                                onCycleSetType = { s -> onCycleSetType(index, s) },
                                onToggleSet = { setIndex ->
                                    if (index == safeFocusedIndex) {
                                        val checking = !activeEx.sets[setIndex].completed
                                        val last = checking && activeEx.sets.count { !it.completed } == 1
                                        pendingAdvance = if (last) index else null
                                        haptic.performHapticFeedback(
                                            if (last) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                                        )
                                        onToggleSetCompleted(index, setIndex)
                                    }
                                },
                                onAddSet = { onAddSet(index) },
                                onShowHowTo = { howToExercise = activeEx },
                                onRequestReplace = {
                                    onCatalogResetFilters()
                                    replaceTargetIndex = index
                                    pickerMode = ActivePickerMode.REPLACE
                                },
                                onRemoveExercise = { onRemoveExercise(index) }
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = workout.exercises,
                    key = { idx, ex -> "${ex.catalogExerciseId ?: ex.exerciseName}_$idx" },
                    contentType = { _, _ -> "exercise_card" }
                ) { exerciseIndex, exercise ->
                    CleanActiveExerciseCard(
                        exercise = exercise,
                        weightStepKg = weightStepKg,
                        onUpdateWeight = { s, v -> onUpdateWeight(exerciseIndex, s, v) },
                        onStepWeight = { s, dir -> onStepWeight(exerciseIndex, s, dir) },
                        onUpdateReps = { s, v -> onUpdateReps(exerciseIndex, s, v) },
                        onCycleSetType = { s -> onCycleSetType(exerciseIndex, s) },
                        onToggleSet = { s ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleSetCompleted(exerciseIndex, s)
                        },
                        onAddSet = { onAddSet(exerciseIndex) },
                        onShowHowTo = {
                            focusedIndex = exerciseIndex
                            viewMode = WorkoutViewMode.FOCUS
                        },
                        onRequestReplace = {
                            onCatalogResetFilters()
                            replaceTargetIndex = exerciseIndex
                            pickerMode = ActivePickerMode.REPLACE
                        },
                        onRemoveExercise = { onRemoveExercise(exerciseIndex) }
                    )
                }
            }

            item(key = "add_exercise", contentType = "add_exercise") {
                OutlinedButton(
                    onClick = {
                        onCatalogResetFilters()
                        replaceTargetIndex = null
                        pickerMode = ActivePickerMode.ADD
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Adicionar exercício")
                }
            }

            item(key = "notes", contentType = "notes") {
                OutlinedTextField(
                    value = workout.notes,
                    onValueChange = onUpdateNotes,
                    placeholder = { Text("Nota do treino") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }

            item(key = "bottom_pad") { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    howToExercise?.let { ex ->
        ModalBottomSheet(
            onDismissRequest = { howToExercise = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(ex.exerciseName, style = MaterialTheme.typography.titleLarge)
                if (ex.instructions.isNotBlank()) {
                    ex.instructions.lines().filter { it.isNotBlank() }.forEachIndexed { i, step ->
                        Text(
                            text = "${i + 1}. $step",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Controle a descida por 2 segundos, mantenha a postura firme e suba de forma explosiva.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Descartar treino?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onCancelWorkout()
                    }
                ) { Text("Descartar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Continuar") }
            }
        )
    }

    if (showEmptyFinishDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyFinishDialog = false },
            title = { Text("Nenhuma série marcada") },
            text = { Text("Finalizar mesmo assim?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyFinishDialog = false
                        onFinishWorkout()
                    }
                ) { Text("Finalizar") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyFinishDialog = false }) { Text("Voltar") }
            }
        )
    }

    pickerMode?.let { mode ->
        ExercisePickerSheet(
            title = if (mode == ActivePickerMode.REPLACE) "Substituir" else "Adicionar exercício",
            results = catalogState.results,
            muscles = catalogState.muscles,
            equipments = catalogState.equipments,
            query = catalogState.query,
            selectedMuscle = catalogState.selectedMuscle,
            selectedEquipment = catalogState.selectedEquipment,
            onQueryChange = onCatalogQueryChange,
            onMuscleSelect = onCatalogMuscleSelect,
            onEquipmentSelect = onCatalogEquipmentSelect,
            showPlanConfigFields = false,
            onDismiss = {
                pickerMode = null
                replaceTargetIndex = null
            },
            onConfirm = { config ->
                if (mode == ActivePickerMode.REPLACE && replaceTargetIndex != null) {
                    onReplaceExercise(replaceTargetIndex!!, config)
                } else {
                    onAddExercise(config)
                    focusedIndex = workout.exercises.size
                }
                pickerMode = null
                replaceTargetIndex = null
            }
        )
    }
}

@Composable
private fun CleanActiveExerciseCard(
    exercise: ActiveExerciseUi,
    weightStepKg: Double,
    onUpdateWeight: (setIndex: Int, value: String) -> Unit,
    onStepWeight: (setIndex: Int, deltaMultiplier: Int) -> Unit,
    onUpdateReps: (setIndex: Int, value: String) -> Unit,
    onCycleSetType: (setIndex: Int) -> Unit,
    onToggleSet: (setIndex: Int) -> Unit,
    onAddSet: () -> Unit,
    onShowHowTo: () -> Unit,
    onRequestReplace: () -> Unit,
    onRemoveExercise: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildList {
                        if (exercise.muscleGroup.isNotBlank()) add(exercise.muscleGroup)
                        exercise.previousBestHint?.let(::add)
                    }.joinToString(" • ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(onClick = onShowHowTo) {
                    Text("Como fazer", color = SecondarySteel, style = MaterialTheme.typography.labelMedium)
                }

                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Ações",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Substituir") },
                            onClick = { menuOpen = false; onRequestReplace() }
                        )
                        DropdownMenuItem(
                            text = { Text("Remover", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onRemoveExercise() }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", modifier = Modifier.width(38.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text("KG", modifier = Modifier.weight(1.5f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text("REPS", modifier = Modifier.weight(0.75f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.width(42.dp))
            }

            Spacer(modifier = Modifier.height(6.dp))

            exercise.sets.forEachIndexed { setIndex, set ->
                val rowTint = if (set.completed) SportCoral.copy(alpha = 0.08f) else Color.Transparent
                val typeBg = when (set.setType) {
                    SetType.WARMUP -> Color(0xFF1A2534)
                    SetType.WORKING -> MaterialTheme.colorScheme.surfaceVariant
                    SetType.FAILURE -> Color(0xFF3E1D13)
                }
                val typeFg = when (set.setType) {
                    SetType.WARMUP -> SecondarySteel
                    SetType.WORKING -> MaterialTheme.colorScheme.onSurface
                    SetType.FAILURE -> Color(0xFFFFC4A8)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(rowTint)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(typeBg)
                                .clickable { onCycleSetType(setIndex) }
                        ) {
                            Text(
                                text = "${set.setNumber}${set.setType.shortLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = typeFg
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(40.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                IconButton(
                                    onClick = { onStepWeight(setIndex, -1) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Remove,
                                        contentDescription = "-$weightStepKg",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CompactNumericInput(
                                    value = set.weightInput,
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Decimal,
                                    onValueChange = { onUpdateWeight(setIndex, it) },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onStepWeight(setIndex, 1) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "+$weightStepKg",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(0.75f)
                                .height(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CompactNumericInput(
                                    value = set.repsInput,
                                    placeholder = "10",
                                    keyboardType = KeyboardType.Number,
                                    onValueChange = { onUpdateReps(setIndex, it) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (set.completed) SportCoral else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onToggleSet(setIndex) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Concluir série",
                                tint = if (set.completed) Color(0xFF120804) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (set.prKind != null) {
                        Text(
                            text = "NOVO PR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SportCoral,
                            modifier = Modifier.padding(start = 42.dp, top = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(onClick = onAddSet, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Série")
            }
        }
    }
}

@Composable
private fun CompactNumericInput(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.titleSmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum"
        ),
        cursorBrush = SolidColor(SportCoral),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center
                    )
                }
                inner()
            }
        },
        modifier = modifier
    )
}

@Composable
private fun FloatingRestBar(
    restTimer: RestTimerState,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit
) {
    val progress = if (restTimer.totalSeconds > 0) {
        (restTimer.remainingSeconds.toFloat() / restTimer.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Canvas(modifier = Modifier.size(28.dp)) {
                    val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = GraphiteOutline,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = SportCoral,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = stroke
                    )
                }
                Text(
                    text = formatDuration(restTimer.remainingSeconds.toLong()),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onAdjust(-15) }) { Text("-15") }
                TextButton(onClick = { onAdjust(30) }) { Text("+30") }
                IconButton(onClick = onSkip) {
                    Icon(Icons.Default.Close, contentDescription = "Pular")
                }
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%02d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
