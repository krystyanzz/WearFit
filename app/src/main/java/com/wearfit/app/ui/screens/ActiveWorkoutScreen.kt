package com.wearfit.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.wearfit.app.ui.components.ExercisePickerSheet
import com.wearfit.app.ui.components.PickedExerciseConfig
import com.wearfit.app.ui.theme.PrGold
import kotlinx.coroutines.delay

private enum class ActivePickerMode { ADD, REPLACE }

private val weightStepOptions = listOf(1.0, 2.5, 5.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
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
    var elapsedSeconds by remember(workout.startedAtMillis) {
        mutableLongStateOf(((System.currentTimeMillis() - workout.startedAtMillis) / 1000L).coerceAtLeast(0L))
    }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showEmptyFinishDialog by rememberSaveable { mutableStateOf(false) }
    var pickerMode by rememberSaveable { mutableStateOf<ActivePickerMode?>(null) }
    var replaceTargetIndex by rememberSaveable { mutableStateOf<Int?>(null) }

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
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${workout.planName} • $completedSets/$totalSets",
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
                            tint = if (keepScreenOn) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { handleFinishRequest() },
                        enabled = !workout.isFinishing,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Text(if (workout.isFinishing) "..." else "Finalizar")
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "step_bar", contentType = "step_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Passo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    weightStepOptions.forEach { step ->
                        val label = if (step % 1.0 == 0.0) "±${step.toInt()}" else "±$step"
                        FilterChip(
                            selected = weightStepKg == step,
                            onClick = { onWeightStepChange(step) },
                            label = { Text("$label kg", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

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
                    onToggleSet = { s -> onToggleSetCompleted(exerciseIndex, s) },
                    onAddSet = { onAddSet(exerciseIndex) },
                    onRequestReplace = {
                        onCatalogResetFilters()
                        replaceTargetIndex = exerciseIndex
                        pickerMode = ActivePickerMode.REPLACE
                    },
                    onRemoveExercise = { onRemoveExercise(exerciseIndex) }
                )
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

            item(key = "bottom_pad") { Spacer(modifier = Modifier.height(12.dp)) }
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
                ) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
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
    onRequestReplace: () -> Unit,
    onRemoveExercise: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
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
                        exercise.previousBestHint?.let(::add)
                        add("${exercise.targetReps} reps")
                        add("${exercise.restSeconds}s")
                    }.joinToString(" • ")
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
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

            // Compact column header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", modifier = Modifier.width(38.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text("KG", modifier = Modifier.weight(1.5f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text("REPS", modifier = Modifier.weight(0.75f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.width(44.dp))
            }

            Spacer(modifier = Modifier.height(6.dp))

            exercise.sets.forEachIndexed { setIndex, set ->
                val rowTint = if (set.completed) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    Color.Transparent
                }
                val typeBg = when (set.setType) {
                    SetType.WARMUP -> MaterialTheme.colorScheme.secondaryContainer
                    SetType.WORKING -> MaterialTheme.colorScheme.surfaceVariant
                    SetType.FAILURE -> Color(0xFF5C1D0C)
                }
                val typeFg = when (set.setType) {
                    SetType.WARMUP -> MaterialTheme.colorScheme.onSecondaryContainer
                    SetType.WORKING -> MaterialTheme.colorScheme.onSurface
                    SetType.FAILURE -> Color(0xFFFFCBA4)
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
                        // Tappable set type badge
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

                        // Weight pill with compact +/- steppers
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

                        // Reps pill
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

                        // Tactile circular check button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (set.completed) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { onToggleSet(setIndex) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Concluir série",
                                tint = if (set.completed) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (set.prKind != null) {
                        Row(
                            modifier = Modifier.padding(start = 42.dp, top = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = PrGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "PR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PrGold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(
                onClick = onAddSet,
                modifier = Modifier.fillMaxWidth()
            ) {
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
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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
        restTimer.remainingSeconds.toFloat() / restTimer.totalSeconds.toFloat()
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = formatDuration(restTimer.remainingSeconds.toLong()),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onAdjust(-15) }) { Text("-15s") }
                    TextButton(onClick = { onAdjust(30) }) { Text("+30s") }
                    IconButton(onClick = onSkip) {
                        Icon(Icons.Default.Close, contentDescription = "Pular")
                    }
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
