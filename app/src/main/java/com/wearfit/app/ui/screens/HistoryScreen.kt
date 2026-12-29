package com.wearfit.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.History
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
    onAutoSync: () -> Unit,
    onSyncSession: (WorkoutSessionEntity) -> Unit,
    onDeleteSession: (WorkoutSessionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var sessionToDelete by remember { mutableStateOf<WorkoutSessionEntity?>(null) }
    var expandedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { onAutoSync() }

    if (sessions.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Sem treinos ainda", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header", contentType = "header") {
            Text("Histórico", style = MaterialTheme.typography.headlineMedium)
        }

        items(sessions, key = { it.session.id }, contentType = { "session" }) { item ->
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
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                MetricCol(value = "${durationMin}m", label = "Tempo")
                MetricCol(value = "${sessionWithSets.totalVolumeKg.toInt()} kg", label = "Volume")
                MetricCol(value = "${sessionWithSets.completedSetsCount}", label = "Séries")
                session.avgHeartRateBpm?.let { bpm ->
                    MetricCol(value = "$bpm", label = "BPM")
                }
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
                        Text(exerciseName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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
