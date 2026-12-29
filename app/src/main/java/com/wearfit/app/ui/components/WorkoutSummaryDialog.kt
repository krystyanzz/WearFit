package com.wearfit.app.ui.components

import com.wearfit.app.ui.theme.MutedSlate
import com.wearfit.app.ui.theme.SecondarySteel
import com.wearfit.app.ui.theme.SportCoral
import com.wearfit.app.ui.theme.GraphiteBg
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.window.Dialog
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

    Dialog(
        onDismissRequest = { onDismiss(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false,
            decorFitsSystemWindows = false)
    ) {
        Column(
            Modifier.fillMaxSize().background(GraphiteBg)
                .background(Brush.verticalGradient(0f to SportCoral.copy(alpha = .16f), .42f to GraphiteBg))
                .safeDrawingPadding().padding(20.dp)
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("TREINO CONCLUÍDO", color = SportCoral, style = MaterialTheme.typography.titleMedium)
                Text(summary.planName, style = MaterialTheme.typography.headlineSmall)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FittedValue("${formatNumber(summary.totalVolumeKg)} kg", minimum = 24,
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 48.sp, lineHeight = 56.sp))
                    Text("Volume total", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                }
                MetricStrip(
                    TrainingMetric("${summary.durationMinutes} min", "Duração"),
                    TrainingMetric(summary.completedSetsCount.toString(), "Séries"),
                    TrainingMetric(summary.avgHeartRateBpm?.toString() ?: "—", "BPM Watch 4", SecondarySteel)
                )
                val telemetry = listOfNotNull(
                    summary.maxHeartRateBpm?.let { "$it BPM máx." },
                    summary.activeCaloriesKcal?.let { "$it kcal ativas" }
                )
                if (telemetry.isNotEmpty()) {
                    Text(telemetry.joinToString(" · "), color = SecondarySteel)
                } else if (summary.avgHeartRateBpm == null) {
                    Text(if (summary.healthConnectConnected)
                        "Os dados do Watch 4 aparecerão no Histórico após a sincronização do Samsung Health."
                    else "Conecte o Health Connect pelo botão Watch 4 para importar batimentos e calorias.",
                        style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
                if (summary.newPrs.isNotEmpty()) PersonalRecordsSection(summary.newPrs)
                if (canUpdatePlan) UpdatePlanCheckbox(updatePlanChecked) { updatePlanChecked = it }
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = { onDismiss(canUpdatePlan && updatePlanChecked) },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("SALVAR E FECHAR", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun PersonalRecordsSection(records: List<PersonalRecordBadge>) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = SportCoral.copy(alpha = .12f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = SportCoral)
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
                        fontWeight = FontWeight.SemiBold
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
