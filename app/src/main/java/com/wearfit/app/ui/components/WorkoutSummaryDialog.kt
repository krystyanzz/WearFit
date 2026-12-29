package com.wearfit.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.wearfit.app.domain.PersonalRecordBadge
import com.wearfit.app.domain.PrKind
import java.text.NumberFormat
import java.util.Locale

data class WorkoutSummaryUi(
    val sessionId: Long,
    val planId: Long?,
    val planName: String,
    val durationMinutes: Long,
    val completedSetsCount: Int,
    val totalVolumeKg: Double,
    val newPrs: List<PersonalRecordBadge>,
    val avgHeartRateBpm: Long?,
    val maxHeartRateBpm: Long?,
    val activeCaloriesKcal: Int?,
    val planWasModified: Boolean,
    val healthConnectConnected: Boolean = true
)

/**
 * Resumo pós-treino. Fechar com o botão voltar equivale a não alterar a ficha; toques fora
 * do diálogo são ignorados para não descartar o resumo por acidente.
 */
@Composable
fun WorkoutSummaryDialog(
    summary: WorkoutSummaryUi,
    onDismiss: (updatePlanWithChanges: Boolean) -> Unit
) {
    var updatePlanChecked by rememberSaveable(summary.sessionId) { mutableStateOf(false) }
    val canUpdatePlan = summary.planWasModified && summary.planId != null

    AlertDialog(
        onDismissRequest = { onDismiss(false) },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Column {
                Text("Treino Concluído!", fontWeight = FontWeight.Bold)
                Text(
                    text = summary.planName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WorkoutMetrics(summary)
                WatchMetrics(summary)
                if (summary.newPrs.isNotEmpty()) {
                    PersonalRecordsSection(summary.newPrs)
                }
                if (canUpdatePlan) {
                    UpdatePlanCheckbox(
                        checked = updatePlanChecked,
                        onCheckedChange = { updatePlanChecked = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDismiss(canUpdatePlan && updatePlanChecked) }) {
                Text("Ir para o Histórico")
            }
        }
    )
}

@Composable
private fun WorkoutMetrics(summary: WorkoutSummaryUi) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Duração", "${summary.durationMinutes} min", Modifier.weight(1f))
            MetricCard("Séries", summary.completedSetsCount.toString(), Modifier.weight(1f))
        }
        MetricCard(
            label = "Volume Total",
            value = "${formatNumber(summary.totalVolumeKg)} kg",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun WatchMetrics(summary: WorkoutSummaryUi) {
    val metrics = listOfNotNull(
        summary.avgHeartRateBpm?.let { "BPM médio" to "$it" },
        summary.maxHeartRateBpm?.let { "BPM máx." to "$it" },
        summary.activeCaloriesKcal?.let { "Kcal ativas" to "$it" }
    )

    if (metrics.isEmpty()) {
        Text(
            text = if (summary.healthConnectConnected) {
                "Batimentos e calorias do Watch 4 aparecerão no Histórico quando o Samsung Health sincronizar."
            } else {
                "Conecte o Health Connect na aba Saúde para importar BPM e calorias do Galaxy Watch 4."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Galaxy Watch 4",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.forEach { (label, value) ->
                MetricCard(label, value, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PersonalRecordsSection(records: List<PersonalRecordBadge>) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PRs batidos neste treino",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            records.forEach { record ->
                Column {
                    Text(
                        text = record.exerciseName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(text = record.describe(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun UpdatePlanCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Atualizar a ficha original com os exercícios alterados hoje",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun PersonalRecordBadge.describe(): String = when (kind) {
    PrKind.MAX_WEIGHT -> "Maior Carga: ${formatNumber(weightKg)} kg × $reps reps"
    PrKind.ESTIMATED_1RM ->
        "1RM Estimado: ${formatNumber(estimated1RmKg)} kg (${formatNumber(weightKg)} kg × $reps)"
    PrKind.BODYWEIGHT_REPS -> "Reps Peso Corporal: $reps reps"
}

private fun formatNumber(value: Double): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR"))
        .apply { maximumFractionDigits = 2 }
        .format(value)
