package com.wearfit.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wearfit.app.ui.theme.*

internal data class TrainingMetric(val value: String, val label: String, val color: Color = IvoryPrimary)

@Composable
internal fun MetricStrip(vararg metrics: TrainingMetric) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        metrics.forEachIndexed { index, metric ->
            if (index > 0) VerticalDivider(Modifier.height(40.dp), color = GraphiteHairline)
            Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                FittedValue(
                    metric.value, color = metric.color, style = MaterialTheme.typography.headlineMedium,
                    minimum = 14
                )
                Text(metric.label, color = MutedSlate, style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun TrainingEmptyState(title: String, description: String, onGoToPlans: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(description, color = MutedSlate, textAlign = TextAlign.Center)
        Button(onClick = onGoToPlans, shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 52.dp)) {
            Text("Ir para o treino de hoje")
        }
    }
}

@Composable
internal fun FittedValue(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = IvoryPrimary,
    style: TextStyle,
    minimum: Int
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val size = (style.fontSize.value.toInt() downTo minimum).firstOrNull {
            measurer.measure(text, style.copy(fontSize = it.sp), maxLines = 1).size.width <= constraints.maxWidth
        } ?: minimum
        Text(text, color = color, style = style, fontSize = size.sp, textAlign = TextAlign.Center)
    }
}
