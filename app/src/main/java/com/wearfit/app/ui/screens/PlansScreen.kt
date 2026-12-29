package com.wearfit.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearfit.app.data.health.HealthOverview
import com.wearfit.app.data.local.ExerciseTemplateEntity
import com.wearfit.app.data.local.WorkoutPlanEntity
import com.wearfit.app.data.local.WorkoutPlanWithExercises
import com.wearfit.app.ui.CatalogPickerState
import com.wearfit.app.ui.components.ExercisePickerSheet
import com.wearfit.app.ui.components.PickedExerciseConfig

@Composable
fun PlansScreen(
    plans: List<WorkoutPlanWithExercises>,
    healthOverview: HealthOverview,
    catalogState: CatalogPickerState,
    onOpenHealthSheet: () -> Unit,
    onOpenCoach: () -> Unit,
    onCatalogQueryChange: (String) -> Unit,
    onCatalogMuscleSelect: (String) -> Unit,
    onCatalogEquipmentSelect: (String) -> Unit,
    onCatalogResetFilters: () -> Unit,
    onStartWorkout: (WorkoutPlanWithExercises) -> Unit,
    onStartFreeWorkout: () -> Unit,
    onCreatePlan: (name: String, description: String) -> Unit,
    onUpdatePlan: (plan: WorkoutPlanEntity, name: String, description: String) -> Unit,
    onDeletePlan: (WorkoutPlanEntity) -> Unit,
    onAddExercise: (planId: Long, config: PickedExerciseConfig) -> Unit,
    onUpdateExercise: (exercise: ExerciseTemplateEntity, targetSets: Int, targetReps: String, restSeconds: Int) -> Unit,
    onMoveExercise: (exercises: List<ExerciseTemplateEntity>, index: Int, direction: Int) -> Unit,
    onDeleteExercise: (ExerciseTemplateEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePlanDialog by rememberSaveable { mutableStateOf(false) }
    var planToEdit by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var planToDelete by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var planForNewExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var expandedPlanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var exerciseToEdit by remember { mutableStateOf<ExerciseTemplateEntity?>(null) }
    var exerciseToDelete by remember { mutableStateOf<ExerciseTemplateEntity?>(null) }
    val planForNewExercise = plans.firstOrNull { it.plan.id == planForNewExerciseId }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial top header
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WearFit",
                    style = MaterialTheme.typography.headlineMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WatchStatusPill(
                        connected = healthOverview.hasAnyPermission,
                        onClick = onOpenHealthSheet
                    )
                    FilledIconButton(
                        onClick = { showCreatePlanDialog = true },
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nova ficha", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Quick action hero row: AI Coach + Free Workout
        item(key = "quick_actions", contentType = "quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1.45f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenCoach)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Coach IA",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onStartFreeWorkout)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Livre",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (plans.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Nenhuma ficha", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onOpenCoach) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Criar com Coach IA")
                        }
                    }
                }
            }
        } else {
            items(plans, key = { it.plan.id }, contentType = { "plan_card" }) { planWithExercises ->
                val isExpanded = expandedPlanId == planWithExercises.plan.id
                CleanPlanCard(
                    planWithExercises = planWithExercises,
                    expanded = isExpanded,
                    onToggleExpand = {
                        expandedPlanId = if (isExpanded) null else planWithExercises.plan.id
                    },
                    onStart = { onStartWorkout(planWithExercises) },
                    onAddExercise = {
                        onCatalogResetFilters()
                        planForNewExerciseId = planWithExercises.plan.id
                    },
                    onEditPlan = { planToEdit = planWithExercises.plan },
                    onDeletePlan = { planToDelete = planWithExercises.plan },
                    onEditExercise = { exerciseToEdit = it },
                    onMoveExercise = { idx, dir ->
                        onMoveExercise(planWithExercises.sortedExercises, idx, dir)
                    },
                    onDeleteExercise = { exerciseToDelete = it }
                )
            }
        }

        item(key = "bottom_space") { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showCreatePlanDialog) {
        PlanEditorDialog(
            title = "Nova ficha",
            confirmLabel = "Criar",
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreatePlanDialog = false },
            onConfirm = { name, description ->
                onCreatePlan(name, description)
                showCreatePlanDialog = false
            }
        )
    }

    planToEdit?.let { target ->
        PlanEditorDialog(
            title = "Editar ficha",
            confirmLabel = "Salvar",
            initialName = target.name,
            initialDescription = target.description,
            onDismiss = { planToEdit = null },
            onConfirm = { name, description ->
                onUpdatePlan(target, name, description)
                planToEdit = null
            }
        )
    }

    planToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("Excluir \"${target.name}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlan(target)
                        planToDelete = null
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    exerciseToEdit?.let { target ->
        EditExerciseDialog(
            exercise = target,
            onDismiss = { exerciseToEdit = null },
            onConfirm = { sets, reps, rest ->
                onUpdateExercise(target, sets, reps, rest)
                exerciseToEdit = null
            }
        )
    }

    exerciseToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { exerciseToDelete = null },
            title = { Text("Remover \"${target.name}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteExercise(target)
                        exerciseToDelete = null
                    }
                ) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { exerciseToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    planForNewExercise?.let { targetPlan ->
        ExercisePickerSheet(
            title = targetPlan.plan.name,
            results = catalogState.results,
            muscles = catalogState.muscles,
            equipments = catalogState.equipments,
            query = catalogState.query,
            selectedMuscle = catalogState.selectedMuscle,
            selectedEquipment = catalogState.selectedEquipment,
            onQueryChange = onCatalogQueryChange,
            onMuscleSelect = onCatalogMuscleSelect,
            onEquipmentSelect = onCatalogEquipmentSelect,
            showPlanConfigFields = true,
            onDismiss = { planForNewExerciseId = null },
            onConfirm = { config ->
                onAddExercise(targetPlan.plan.id, config)
                planForNewExerciseId = null
            }
        )
    }
}

@Composable
private fun WatchStatusPill(
    connected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (connected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
            )
            Icon(
                imageVector = Icons.Default.Watch,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Watch",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun CleanPlanCard(
    planWithExercises: WorkoutPlanWithExercises,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onStart: () -> Unit,
    onAddExercise: () -> Unit,
    onEditPlan: () -> Unit,
    onDeletePlan: () -> Unit,
    onEditExercise: (ExerciseTemplateEntity) -> Unit,
    onMoveExercise: (index: Int, direction: Int) -> Unit,
    onDeleteExercise: (ExerciseTemplateEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val exercises = planWithExercises.sortedExercises
    val totalSets = exercises.sumOf { it.targetSets }
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = planWithExercises.plan.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${exercises.size} exercícios • $totalSets séries",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onStart,
                    enabled = exercises.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Treinar")
                }

                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opções",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Adicionar exercício") },
                            onClick = { menuOpen = false; onAddExercise() }
                        )
                        DropdownMenuItem(
                            text = { Text("Editar ficha") },
                            onClick = { menuOpen = false; onEditPlan() }
                        )
                        DropdownMenuItem(
                            text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onDeletePlan() }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    exercises.forEachIndexed { index, exercise ->
                        ExerciseTemplateRow(
                            exercise = exercise,
                            canMoveUp = index > 0,
                            canMoveDown = index < exercises.lastIndex,
                            onMoveUp = { onMoveExercise(index, -1) },
                            onMoveDown = { onMoveExercise(index, 1) },
                            onEdit = { onEditExercise(exercise) },
                            onDelete = { onDeleteExercise(exercise) }
                        )
                    }
                    TextButton(
                        onClick = onAddExercise,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Exercício")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseTemplateRow(
    exercise: ExerciseTemplateEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = exercise.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${exercise.targetSets}×${exercise.targetReps} • ${exercise.restSeconds}s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Ações",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Editar") },
                    onClick = { menuOpen = false; onEdit() }
                )
                if (canMoveUp) {
                    DropdownMenuItem(
                        text = { Text("Mover para cima") },
                        onClick = { menuOpen = false; onMoveUp() }
                    )
                }
                if (canMoveDown) {
                    DropdownMenuItem(
                        text = { Text("Mover para baixo") },
                        onClick = { menuOpen = false; onMoveDown() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Remover", color = MaterialTheme.colorScheme.error) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun PlanEditorDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Nota curta (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, description) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun EditExerciseDialog(
    exercise: ExerciseTemplateEntity,
    onDismiss: () -> Unit,
    onConfirm: (sets: Int, reps: String, restSeconds: Int) -> Unit
) {
    var setsText by remember { mutableStateOf(exercise.targetSets.toString()) }
    var repsText by remember { mutableStateOf(exercise.targetReps) }
    var restText by remember { mutableStateOf(exercise.restSeconds.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Séries") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it.take(12) },
                        label = { Text("Reps") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = restText,
                    onValueChange = { restText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Descanso (s)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        setsText.toIntOrNull() ?: exercise.targetSets,
                        repsText.ifBlank { "8-12" },
                        restText.toIntOrNull() ?: exercise.restSeconds
                    )
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
