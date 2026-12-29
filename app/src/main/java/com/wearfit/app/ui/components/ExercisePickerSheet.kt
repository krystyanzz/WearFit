package com.wearfit.app.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import com.wearfit.app.data.local.ExerciseCatalogEntity

private const val DEFAULT_SETS = 3
private const val DEFAULT_REPS = "8-12"
private const val DEFAULT_REST_SECONDS = 90
private const val MAX_SETS = 15
private const val MIN_REST_SECONDS = 15
private const val MAX_REST_SECONDS = 600

/** [muscleGroup] é sempre o rótulo legível ("Bíceps"), igual ao gravado nas fichas. */
data class PickedExerciseConfig(
    val catalogExerciseId: String?,
    val name: String,
    val muscleGroup: String,
    val targetSets: Int,
    val targetReps: String,
    val restSeconds: Int
)

private enum class PickerStep { BROWSE, CONFIGURE, CUSTOM }

/**
 * Seletor de exercícios do catálogo. Filtro vazio (`""`) em [selectedMuscle] e
 * [selectedEquipment] significa "Todos", como em `WorkoutDao.searchCatalog`.
 * Quem chama é responsável por remover a sheet após [onConfirm] ou [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    title: String,
    results: List<ExerciseCatalogEntity>,
    muscles: List<String>,
    equipments: List<String>,
    query: String,
    selectedMuscle: String,
    selectedEquipment: String,
    onQueryChange: (String) -> Unit,
    onMuscleSelect: (String) -> Unit,
    onEquipmentSelect: (String) -> Unit,
    showPlanConfigFields: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (PickedExerciseConfig) -> Unit
) {
    var step by rememberSaveable { mutableStateOf(PickerStep.BROWSE) }
    var pickedId by rememberSaveable { mutableStateOf("") }
    var pickedName by rememberSaveable { mutableStateOf("") }
    var pickedMuscle by rememberSaveable { mutableStateOf("") }

    // Mantido aqui para preservar a rolagem ao voltar das sub-etapas.
    val listState = rememberLazyListState()
    LaunchedEffect(query, selectedMuscle, selectedEquipment) {
        listState.scrollToItem(0)
    }

    ModalBottomSheet(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BackHandler(enabled = step != PickerStep.BROWSE) { step = PickerStep.BROWSE }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.95f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            SheetHeader(
                title = when (step) {
                    PickerStep.BROWSE -> title
                    PickerStep.CONFIGURE -> "Configurar exercício"
                    PickerStep.CUSTOM -> "Exercício personalizado"
                },
                onBack = if (step == PickerStep.BROWSE) null else ({ step = PickerStep.BROWSE }),
                onClose = onDismiss
            )

            when (step) {
                PickerStep.BROWSE -> BrowseStep(
                    results = results,
                    muscles = muscles,
                    equipments = equipments,
                    query = query,
                    selectedMuscle = selectedMuscle,
                    selectedEquipment = selectedEquipment,
                    listState = listState,
                    onQueryChange = onQueryChange,
                    onMuscleSelect = onMuscleSelect,
                    onEquipmentSelect = onEquipmentSelect,
                    onCreateCustom = { step = PickerStep.CUSTOM },
                    onPick = { exercise ->
                        val muscleLabel =
                            ExerciseCatalogFormatter.formatMuscleLabel(exercise.primaryMuscle)
                        if (showPlanConfigFields) {
                            pickedId = exercise.id
                            pickedName = exercise.name
                            pickedMuscle = muscleLabel
                            step = PickerStep.CONFIGURE
                        } else {
                            onConfirm(
                                PickedExerciseConfig(
                                    catalogExerciseId = exercise.id,
                                    name = exercise.name,
                                    muscleGroup = muscleLabel,
                                    targetSets = DEFAULT_SETS,
                                    targetReps = DEFAULT_REPS,
                                    restSeconds = DEFAULT_REST_SECONDS
                                )
                            )
                        }
                    }
                )

                PickerStep.CONFIGURE -> ConfigureStep(
                    name = pickedName,
                    muscleLabel = pickedMuscle,
                    onConfirm = { sets, reps, rest ->
                        onConfirm(
                            PickedExerciseConfig(pickedId, pickedName, pickedMuscle, sets, reps, rest)
                        )
                    }
                )

                PickerStep.CUSTOM -> CustomStep(
                    initialName = query.trim(),
                    muscles = muscles,
                    showPlanConfigFields = showPlanConfigFields,
                    onConfirm = onConfirm
                )
            }
        }
    }
}

@Composable
private fun SheetHeader(title: String, onBack: (() -> Unit)?, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (onBack == null) 16.dp else 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Fechar")
        }
    }
}

@Composable
private fun BrowseStep(
    results: List<ExerciseCatalogEntity>,
    muscles: List<String>,
    equipments: List<String>,
    query: String,
    selectedMuscle: String,
    selectedEquipment: String,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onMuscleSelect: (String) -> Unit,
    onEquipmentSelect: (String) -> Unit,
    onCreateCustom: () -> Unit,
    onPick: (ExerciseCatalogEntity) -> Unit
) {
    Column {
        OutlinedTextField(
            shape = RoundedCornerShape(12.dp),
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Buscar entre 873 exercícios...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Limpar busca")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        // Filtros rolam junto com a lista para sobrar espaço quando o teclado está aberto.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header:filters", contentType = "filters") {
                Column {
                    FilterChipRow(
                        options = muscles,
                        selected = selectedMuscle,
                        label = ExerciseCatalogFormatter::formatMuscleLabel,
                        allLabel = "Todos os músculos",
                        onSelect = onMuscleSelect
                    )
                    FilterChipRow(
                        options = equipments,
                        selected = selectedEquipment,
                        label = ExerciseCatalogFormatter::formatEquipmentLabel,
                        allLabel = "Todos os equipamentos",
                        onSelect = onEquipmentSelect
                    )
                }
            }

            item(key = "header:custom", contentType = "custom") {
                OutlinedButton(
                    shape = RoundedCornerShape(12.dp),
                    onClick = onCreateCustom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Criar exercício personalizado")
                }
            }

            if (results.isEmpty()) {
                item(key = "header:empty", contentType = "empty") {
                    Text(
                        text = "Nenhum exercício encontrado. Ajuste a busca ou os filtros, " +
                            "ou crie um exercício personalizado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }

            items(results, key = { it.id }, contentType = { "exercise" }) { exercise ->
                ExerciseResultCard(
                    exercise = exercise,
                    onPick = { onPick(exercise) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterChipRow(
    options: List<String>,
    selected: String,
    label: (String) -> String,
    allLabel: String,
    onSelect: (String) -> Unit
) {
    val visibleOptions = remember(options) { options.filter { it.isNotBlank() }.distinct() }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "") {
            FilterChip(
                shape = RoundedCornerShape(6.dp),
                selected = selected.isEmpty(),
                onClick = { onSelect("") },
                label = { Text(allLabel) }
            )
        }
        items(visibleOptions, key = { it }) { option ->
            FilterChip(
                shape = RoundedCornerShape(6.dp),
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) }
            )
        }
    }
}

@Composable
private fun ExerciseResultCard(
    exercise: ExerciseCatalogEntity,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val subtitle = remember(exercise) {
        listOf(
            ExerciseCatalogFormatter.formatMuscleLabel(exercise.primaryMuscle),
            ExerciseCatalogFormatter.formatEquipmentLabel(exercise.equipment)
        ).filter { it.isNotBlank() }.joinToString(" • ")
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Selecionar exercício", onClick = onPick)
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (exercise.instructions.isNotBlank()) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) {
                            "Ocultar instruções de ${exercise.name}"
                        } else {
                            "Ver instruções de ${exercise.name}"
                        }
                    )
                }
            }
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = exercise.instructions,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun ConfigureStep(
    name: String,
    muscleLabel: String,
    onConfirm: (sets: Int, reps: String, restSeconds: Int) -> Unit
) {
    var sets by rememberSaveable { mutableStateOf(DEFAULT_SETS.toString()) }
    var reps by rememberSaveable { mutableStateOf(DEFAULT_REPS) }
    var rest by rememberSaveable { mutableStateOf(DEFAULT_REST_SECONDS.toString()) }
    val validSets = parseSets(sets)
    val validRest = parseRest(rest)

    FormColumn {
        Column {
            Text(text = name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (muscleLabel.isNotBlank()) {
                Text(
                    text = muscleLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        PlanConfigFields(
            sets = sets,
            reps = reps,
            rest = rest,
            onSetsChange = { sets = it },
            onRepsChange = { reps = it },
            onRestChange = { rest = it }
        )
        Button(
            shape = RoundedCornerShape(12.dp),
            onClick = {
                if (validSets != null && validRest != null) {
                    onConfirm(validSets, reps.trim(), validRest)
                }
            },
            enabled = validSets != null && validRest != null && reps.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Adicionar exercício")
        }
    }
}

@Composable
private fun CustomStep(
    initialName: String,
    muscles: List<String>,
    showPlanConfigFields: Boolean,
    onConfirm: (PickedExerciseConfig) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var muscleGroup by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf(DEFAULT_SETS.toString()) }
    var reps by rememberSaveable { mutableStateOf(DEFAULT_REPS) }
    var rest by rememberSaveable { mutableStateOf(DEFAULT_REST_SECONDS.toString()) }
    val validSets = parseSets(sets)
    val validRest = parseRest(rest)
    val muscleLabels = remember(muscles) {
        muscles.filter { it.isNotBlank() }
            .map(ExerciseCatalogFormatter::formatMuscleLabel)
            .distinct()
    }

    FormColumn {
        OutlinedTextField(
            shape = RoundedCornerShape(12.dp),
            value = name,
            onValueChange = { name = it },
            label = { Text("Nome do exercício") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            shape = RoundedCornerShape(12.dp),
            value = muscleGroup,
            onValueChange = { muscleGroup = it },
            label = { Text("Grupo muscular (opcional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = if (showPlanConfigFields) ImeAction.Next else ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(muscleLabels, key = { it }) { label ->
                FilterChip(
                    shape = RoundedCornerShape(6.dp),
                    selected = label == muscleGroup,
                    onClick = { muscleGroup = label },
                    label = { Text(label) }
                )
            }
        }
        if (showPlanConfigFields) {
            PlanConfigFields(
                sets = sets,
                reps = reps,
                rest = rest,
                onSetsChange = { sets = it },
                onRepsChange = { reps = it },
                onRestChange = { rest = it }
            )
        }
        Button(
            shape = RoundedCornerShape(12.dp),
            onClick = {
                if (validSets != null && validRest != null) {
                    onConfirm(
                        PickedExerciseConfig(
                            catalogExerciseId = null,
                            name = name.trim(),
                            muscleGroup = muscleGroup.trim(),
                            targetSets = validSets,
                            targetReps = reps.trim(),
                            restSeconds = validRest
                        )
                    )
                }
            },
            enabled = name.isNotBlank() && validSets != null && validRest != null && reps.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Criar e adicionar")
        }
    }
}

@Composable
private fun FormColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun PlanConfigFields(
    sets: String,
    reps: String,
    rest: String,
    onSetsChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onRestChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                shape = RoundedCornerShape(12.dp),
                value = sets,
                onValueChange = { onSetsChange(it.filter(Char::isDigit).take(2)) },
                label = { Text("Séries") },
                supportingText = { Text("1 a $MAX_SETS") },
                isError = parseSets(sets) == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                shape = RoundedCornerShape(12.dp),
                value = reps,
                onValueChange = onRepsChange,
                label = { Text("Repetições") },
                supportingText = { Text("Ex.: 8-12") },
                isError = reps.isBlank(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            shape = RoundedCornerShape(12.dp),
            value = rest,
            onValueChange = { onRestChange(it.filter(Char::isDigit).take(3)) },
            label = { Text("Descanso (segundos)") },
            supportingText = { Text("$MIN_REST_SECONDS a $MAX_REST_SECONDS") },
            isError = parseRest(rest) == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun parseSets(raw: String): Int? = raw.toIntOrNull()?.takeIf { it in 1..MAX_SETS }

private fun parseRest(raw: String): Int? = raw.toIntOrNull()?.takeIf { it in MIN_REST_SECONDS..MAX_REST_SECONDS }
