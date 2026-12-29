package com.wearfit.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wearfit.app.data.ai.UserTrainingProfile
import com.wearfit.app.ui.CoachReveal
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearfit.app.data.ai.CoachSuggestedPlan
import com.wearfit.app.data.ai.CoachWorkoutSplit
import com.wearfit.app.ui.theme.SecondarySteel
import com.wearfit.app.ui.theme.SportCoral
import kotlinx.coroutines.delay

@Immutable
data class CoachChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val split: CoachWorkoutSplit? = null
)

@Immutable
data class CoachUiState(
    val userProfile: UserTrainingProfile = UserTrainingProfile(),
    val messages: List<CoachChatMessage> = emptyList(),
    val reveal: CoachReveal? = null,
    val isLoading: Boolean = false,
    val proxyUrl: String = "",
    val deviceId: String = "",
    val apiKey: String = "",
    val modelId: String = "qwen/qwen-2.5-72b-instruct:free",
    val quickSuggestions: List<String> = listOf(
        "Gracyanne Barbosa",
        "Cristiano Ronaldo",
        "Ramon Dino",
        "Chris Bumstead",
        "Vivi Winkler",
        "Sam Sulek"
    ),
    val rotatingHints: List<String> = listOf(
        "Quero treinar igual a Gracyanne",
        "Quero treinar igual o Cristiano Ronaldo",
        "Quero treinar como Ramon Dino",
        "Quero treinar como Chris Bumstead"
    )
)

@Composable
fun CoachScreen(
    state: CoachUiState,
    userPlansCount: Int,
    onClearProfile: () -> Unit,
    onClearChat: () -> Unit,
    onFinishReveal: (Long) -> Unit,
    onSendPrompt: (String) -> Unit,
    onRotateSuggestions: () -> Unit,
    onApplySplit: (CoachWorkoutSplit, replaceExisting: Boolean) -> Unit,
    onStartDay: (CoachSuggestedPlan) -> Unit,
    onSaveSettings: (proxyUrl: String, apiKey: String, modelId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var splitPendingApply by remember { mutableStateOf<CoachWorkoutSplit?>(null) }
    var hintIndex by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.rotatingHints) {
        if (state.rotatingHints.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4_500L)
            hintIndex = (hintIndex + 1) % state.rotatingHints.size
        }
    }

    LaunchedEffect(state.messages.lastOrNull()?.id, state.isLoading) {
        if (state.messages.isEmpty()) return@LaunchedEffect
        val target = if (state.isLoading) state.messages.size else state.messages.lastIndex
        listState.animateScrollToItem(target)
        // Follow line breaks and card expansion, without restarting scroll on every token.
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == target }?.size
        }.collect { height ->
            if (height != null && listState.canScrollForward) {
                listState.animateScrollToItem(target, scrollOffset = height)
            }
        }
    }

    fun submit() {
        val text = inputText.trim()
        if (text.isEmpty() || state.isLoading) return
        inputText = ""
        onSendPrompt(text)
    }

    val placeholderHint = state.rotatingHints.getOrElse(hintIndex) { "Como você quer treinar durante a semana?" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Coach", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (state.messages.isNotEmpty()) {
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Limpar conversa", tint = SecondarySteel)
                    }
                }
                IconButton(onClick = onRotateSuggestions) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Outras sugestões",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Preferências",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!state.userProfile.isEmpty) {
            val chips = remember(state.userProfile) { state.userProfile.toDisplayChips() }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(chips, key = { it }, contentType = { "profile" }) { chip ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(chip, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
                item(key = "clear", contentType = "action") {
                    TextButton(onClick = onClearProfile) { Text("Limpar perfil") }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.messages.isEmpty()) {
                item(key = "welcome", contentType = "welcome") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Vamos montar sua carteira semanal",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Escolha uma inspiração ou conte seu objetivo para treinar de 3 a 6 dias por semana.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.quickSuggestions, key = { it }) { name ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onSendPrompt("Quero uma carteira semanal no estilo de $name") },
                                    label = { Text(name, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            }

            items(
                items = state.messages,
                key = { it.id },
                contentType = { if (it.isUser) "user" else "coach" }
            ) { msg ->
                CoachMessageBubble(
                    message = msg,
                    reveal = state.reveal?.takeIf { it.messageId == msg.id },
                    onFinishReveal = onFinishReveal,
                    userPlansCount = userPlansCount,
                    onQuickReply = onSendPrompt,
                    onRequestApplySplit = { split ->
                        if (userPlansCount > 0) {
                            splitPendingApply = split
                        } else {
                            onApplySplit(split, false)
                        }
                    },
                    onStartDay = onStartDay
                )
            }

            if (state.isLoading) {
                item(key = "loading", contentType = "loading") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SportCoral
                        )
                        Text(
                            text = "Analisando treinos...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (state.messages.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                items(state.quickSuggestions.take(6), key = { "bar_$it" }) { name ->
                    FilterChip(
                        selected = false,
                        onClick = { onSendPrompt("Quero uma carteira semanal no estilo de $name") },
                        label = { Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = placeholderHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier.weight(1f)
            )

            FilledIconButton(
                onClick = { submit() },
                enabled = inputText.isNotBlank() && !state.isLoading,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
            }
        }
    }

    splitPendingApply?.let { split ->
        AlertDialog(
            onDismissRequest = { splitPendingApply = null },
            title = { Text("Aplicar carteira (${split.days.size} dias)?") },
            text = {
                Text("Você já tem $userPlansCount ficha(s). Quer substituir sua carteira atual ou adicionar esses ${split.days.size} dias junto? Seu histórico de treinos não é apagado.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplySplit(split, true)
                        splitPendingApply = null
                    }
                ) { Text("Substituir carteira") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onApplySplit(split, false)
                        splitPendingApply = null
                    }
                ) { Text("Adicionar junto") }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Limpar conversa?") },
            text = { Text("Seu perfil e seus treinos salvos serão mantidos.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearChat()
                }) { Text("Limpar") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } }
        )
    }

    if (showSettings) {
        CoachSettingsDialog(
            initialProxy = state.proxyUrl,
            initialKey = state.apiKey,
            initialModel = state.modelId,
            onDismiss = { showSettings = false },
            onSave = { proxy, key, model ->
                onSaveSettings(proxy, key, model)
                showSettings = false
            }
        )
    }
}

@Composable
private fun CoachMessageBubble(
    message: CoachChatMessage,
    reveal: CoachReveal?,
    onFinishReveal: (Long) -> Unit,
    userPlansCount: Int,
    onQuickReply: (String) -> Unit,
    onRequestApplySplit: (CoachWorkoutSplit) -> Unit,
    onStartDay: (CoachSuggestedPlan) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            shape = RoundedCornerShape(18.dp)
        ) {
            val content = if (reveal == null) Modifier else Modifier.clickable(
                onClickLabel = "Mostrar resposta completa"
            ) { onFinishReveal(message.id) }
            Text(
                text = if (reveal == null) androidx.compose.ui.text.AnnotatedString(message.text)
                    else streamingText(message.text, reveal),
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isUser) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = content.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        message.split?.let { split ->
            AnimatedVisibility(
                visible = reveal == null,
                enter = fadeIn(tween(260)) + expandVertically(tween(260), expandFrom = Alignment.Top)
            ) {
                MultiDaySplitCard(
                    split = split,
                    userPlansCount = userPlansCount,
                    onAdaptToUserDays = {
                        if (userPlansCount in 2..6) {
                            onQuickReply("Adapta essa carteira para $userPlansCount dias")
                        }
                    },
                    onApplySplit = { onRequestApplySplit(split) },
                    onStartDay = onStartDay
                )
            }
        }
    }
}

@Composable
private fun streamingText(text: String, reveal: CoachReveal): androidx.compose.ui.text.AnnotatedString {
    val end by reveal.visibleEnd.collectAsStateWithLifecycle()
    val alpha by rememberInfiniteTransition(label = "Cursor").animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "Opacidade"
    )
    return buildAnnotatedString {
        append(text, 0, end)
        withStyle(SpanStyle(color = SportCoral.copy(alpha = alpha))) { append("▍") }
    }
}

@Composable
private fun MultiDaySplitCard(
    split: CoachWorkoutSplit,
    userPlansCount: Int,
    onAdaptToUserDays: () -> Unit,
    onApplySplit: () -> Unit,
    onStartDay: (CoachSuggestedPlan) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDayIndex by rememberSaveable(split.splitName, split.days.size) { mutableIntStateOf(0) }
    val safeIndex = selectedDayIndex.coerceIn(0, (split.days.size - 1).coerceAtLeast(0))
    val currentDay = split.days.getOrNull(safeIndex) ?: return

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = split.splitName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            split.comparison?.let { cmp ->
                val cmpText = buildString {
                    append("${cmp.targetDaysCount} dias")
                    if (cmp.userDaysCount > 0) {
                        append(" vs. seus ${cmp.userDaysCount}")
                        append(" • ${cmp.commonExercises.size} em comum")
                    }
                }
                Text(
                    text = cmpText,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondarySteel
                )
            }

            if (split.days.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(split.days, key = { idx, d -> "${d.dayLabel}_$idx" }) { idx, day ->
                        FilterChip(
                            selected = idx == safeIndex,
                            onClick = { selectedDayIndex = idx },
                            label = { Text(day.dayLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = currentDay.planName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            currentDay.exercises.forEachIndexed { idx, ex ->
                if (idx > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ex.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${ex.sets}×${ex.reps}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SportCoral
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onApplySplit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.25f)
                ) {
                    Text(
                        text = if (split.days.size > 1) "Aplicar carteira" else "Salvar"
                    )
                }
                Button(
                    onClick = { onStartDay(currentDay) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(currentDay.dayLabel, maxLines = 1)
                }
            }

            if (userPlansCount in 2..6 && userPlansCount != split.days.size) {
                TextButton(
                    onClick = onAdaptToUserDays,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = "Adaptar para meus $userPlansCount dias",
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondarySteel
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachSettingsDialog(
    initialProxy: String,
    initialKey: String,
    initialModel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var proxy by rememberSaveable { mutableStateOf(initialProxy) }
    var apiKey by remember { mutableStateOf(initialKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preferências do Coach") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "O servidor tem prioridade. Sem conexão, o Coach usa as carteiras offline.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = proxy,
                    onValueChange = { proxy = it },
                    label = { Text("Servidor do Coach (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Chave pessoal (opcional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(proxy, apiKey, initialModel) }) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
