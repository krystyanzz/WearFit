package com.wearfit.app.ui.screens

import androidx.compose.foundation.background
import java.util.Locale
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import java.time.LocalDate
import com.wearfit.app.ui.theme.MutedSlate
import com.wearfit.app.ui.theme.SecondarySteel
import com.wearfit.app.ui.components.TrainingEmptyState
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearfit.app.data.local.SetType
import com.wearfit.app.data.local.WorkoutSessionEntity
import com.wearfit.app.data.local.WorkoutSessionWithSets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val sessionDateFormatter = DateTimeFormatter.ofPattern("dd/MM • HH:mm")

@Composable
fun HistoryScreen(
    sessions: List<WorkoutSessionWithSets>,
    onGoToPlans: () -> Unit,
    onAutoSync: () -> Unit,
    onSyncSession: (WorkoutSessionEntity) -> Unit,
    onDeleteSession: (WorkoutSessionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var sessionToDelete by remember { mutableStateOf<WorkoutSessionEntity?>(null) }
    var expandedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { onAutoSync() }

    if (sessions.isEmpty()) {
        TrainingEmptyState(
            "Seu histórico começa aqui",
            "Salve um treino para rever suas séries e comparar o esforço com os batimentos do Galaxy Watch 4.",
            onGoToPlans, modifier
        )
        return
    }

    val zone = ZoneId.systemDefault()
    val monday = LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val periods = remember(sessions, zone, monday) {
        val locale = Locale.forLanguageTag("pt-BR")
        val month = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
        sessions.sortedByDescending { it.session.startedAt }.groupBy {
            val date = Instant.ofEpochMilli(it.session.startedAt).atZone(zone).toLocalDate()
            when {
                date >= monday -> "ESTA SEMANA"
                date >= monday.minusWeeks(1) -> "SEMANA PASSADA"
                else -> date.format(month).uppercase(locale)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header", contentType = "header") {
            Text("Histórico", style = MaterialTheme.typography.headlineMedium)
        }

        periods.forEach { (period, group) ->
            item(key = period, contentType = "period") {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(period, style = MaterialTheme.typography.labelMedium)
                    val count = if (group.size == 1) "1 sessão" else "${group.size} sessões"
                    Text("$count · ${group.sumOf { it.totalVolumeKg }.toInt()} kg", color = MutedSlate,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            items(group, key = { it.session.id }, contentType = { "session" }) { item ->
                val expanded = expandedSessionId == item.session.id
                CleanHistoryCard(
                    sessionWithSets = item,
                    expanded = expanded,
                    onToggleExpand = { expandedSessionId = if (expanded) null else item.session.id },
                    onSync = { onSyncSession(item.session) },
                    onRequestDelete = { sessionToDelete = item.session }
                )
            }
        }
    }

    sessionToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            title = { Text("Excluir \"${target.planName}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSession(target)
                        sessionToDelete = null
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun CleanHistoryCard(
    sessionWithSets: WorkoutSessionWithSets,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSync: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = sessionWithSets.session
    val endedAt = session.endedAt ?: session.startedAt
    val durationMin = ((endedAt - session.startedAt) / 60_000L).coerceAtLeast(1L)
    val formattedDate = Instant.ofEpochMilli(session.startedAt)
        .atZone(ZoneId.systemDefault())
        .format(sessionDateFormatter)
    val groupedExercises = remember(sessionWithSets.sets) {
        sessionWithSets.sets.groupBy { it.exerciseName }
    }
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.planName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                session.avgHeartRateBpm?.let { bpm ->
                    Text("$bpm BPM", Modifier.background(SecondarySteel.copy(alpha = .12f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp), color = SecondarySteel,
                        style = MaterialTheme.typography.labelMedium)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Ações",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Sincronizar Watch") },
                            onClick = { menuOpen = false; onSync() }
                        )
                        DropdownMenuItem(
                            text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onRequestDelete() }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCol(value = "${durationMin}m", label = "Tempo")
                MetricCol(value = "${sessionWithSets.totalVolumeKg.toInt()} kg", label = "Volume")
                MetricCol(value = "${sessionWithSets.completedSetsCount}", label = "Séries")
                session.activeCaloriesKcal?.let { kcal ->
                    MetricCol(value = "$kcal", label = "Kcal")
                }
            }

            AnimatedVisibility(visible = expanded && groupedExercises.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    groupedExercises.forEach { (exerciseName, sets) ->
                        val summary = sets.joinToString(" · ") { s ->
                            val w = if (s.weightKg % 1.0 == 0.0) s.weightKg.toInt().toString() else s.weightKg.toString()
                            val tag = if (s.setType != SetType.WORKING) "${s.setType.shortLabel} " else ""
                            "$tag${w}×${s.reps}"
                        }
                        Text(exerciseName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCol(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
