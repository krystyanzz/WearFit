package com.wearfit.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearfit.app.domain.ExerciseProgressSummary
import com.wearfit.app.domain.ExerciseSessionPoint
import com.wearfit.app.domain.OverallProgressSummary
import com.wearfit.app.ui.components.WeeklyMuscleHeatmap
import com.wearfit.app.ui.theme.SportCoral
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val ptBr: Locale = Locale.forLanguageTag("pt-BR")
private val fullDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm", ptBr)
private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM", ptBr)
private val shortDateWithYearFormatter = DateTimeFormatter.ofPattern("dd/MM/yy", ptBr)

private const val GRID_LINES = 4

private enum class ProgressMetric(val label: String) {
    MAX_WEIGHT("Carga Máx."),
    ESTIMATED_1RM("1RM Est."),
    VOLUME("Volume");

    fun valueOf(point: ExerciseSessionPoint): Double = when (this) {
        MAX_WEIGHT -> point.maxWeightKg
        ESTIMATED_1RM -> point.bestEstimated1RmKg
        VOLUME -> point.totalVolumeKg
    }
}

@Composable
fun ProgressScreen(
    summary: OverallProgressSummary,
    modifier: Modifier = Modifier
) {
    if (summary.exerciseSummaries.isEmpty()) {
        EmptyProgress(modifier)
        return
    }

    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMetric by rememberSaveable { mutableStateOf(ProgressMetric.MAX_WEIGHT) }
    // O exercício salvo pode ter sumido (sessão excluída): volta para o mais treinado.
    val selectedExercise = summary.exerciseSummaries.firstOrNull { it.exerciseKey == selectedKey }
        ?: summary.exerciseSummaries.first()

    // Os insets do sistema já são aplicados pelo Scaffold do app.
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header", contentType = "header") {
            Text(
                text = "Evolução",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item(key = "overview", contentType = "overview") {
            OverviewCards(summary, Modifier.padding(horizontal = 16.dp))
        }

        if (summary.weeklyMuscleIntensity.isNotEmpty()) {
            item(key = "muscle_heatmap", contentType = "heatmap") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Mapa muscular (7 dias)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        WeeklyMuscleHeatmap(
                            muscleIntensities = summary.weeklyMuscleIntensity,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                    }
                }
            }
        }

        item(key = "exercises", contentType = "exercises") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = summary.exerciseSummaries,
                    key = { it.exerciseKey },
                    contentType = { "exercise" }
                ) { exercise ->
                    FilterChip(
                        selected = exercise.exerciseKey == selectedExercise.exerciseKey,
                        onClick = { selectedKey = exercise.exerciseKey },
                        label = { Text(exercise.exerciseName, maxLines = 1) }
                    )
                }
            }
        }

        item(key = "records", contentType = "records") {
            RecordCards(selectedExercise, Modifier.padding(horizontal = 16.dp))
        }

        item(key = "chart", contentType = "chart") {
            ChartCard(
                selectedExercise = selectedExercise,
                selectedMetric = selectedMetric,
                onMetricSelected = { selectedMetric = it },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "sessions-title", contentType = "sessions-title") {
            Text(
                text = "Sessões (${selectedExercise.totalSessions})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        items(
            items = selectedExercise.points.asReversed(),
            key = { it.sessionId },
            contentType = { "session" }
        ) { point ->
            SessionPointCard(point, Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun EmptyProgress(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ShowChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text("Seu progresso começa aqui", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "Conclua um treino para acompanhar seus recordes e a evolução de cada exercício.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OverviewCards(summary: OverallProgressSummary, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatRow {
            StatCard("Últimos 7 dias", formatWorkouts(summary.workoutsLast7Days), Modifier.weight(1f).fillMaxHeight())
            StatCard("Últimos 30 dias", formatWorkouts(summary.workoutsLast30Days), Modifier.weight(1f).fillMaxHeight())
        }
        StatCard(
            label = "Volume (30d)",
            value = formatKg(summary.totalVolumeLast30DaysKg, fractionDigits = 0),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RecordCards(exercise: ExerciseProgressSummary, modifier: Modifier = Modifier) {
    val isBodyweight = exercise.bestWeightKg == 0.0
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Recordes pessoais",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        StatRow {
            StatCard(
                label = "Maior Carga",
                value = if (isBodyweight) "Peso corporal" else formatKg(exercise.bestWeightKg),
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            if (isBodyweight) {
                StatCard("Máx. Reps", "${exercise.maxBodyweightReps} reps", Modifier.weight(1f).fillMaxHeight())
            } else {
                StatCard(
                    label = "1RM Estimado (Epley)",
                    value = formatKg(exercise.bestEstimated1RmKg),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

/** Linha de cards com a altura do mais alto. */
@Composable
private fun StatRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ChartCard(
    selectedExercise: ExerciseProgressSummary,
    selectedMetric: ProgressMetric,
    onMetricSelected: (ProgressMetric) -> Unit,
    modifier: Modifier = Modifier
) {
    val series = remember(selectedExercise, selectedMetric) {
        buildChartSeries(selectedExercise.points, selectedMetric)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Evolução (kg)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = selectedExercise.exerciseName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProgressMetric.entries.forEach { metric ->
                    FilterChip(
                        selected = metric == selectedMetric,
                        onClick = { onMetricSelected(metric) },
                        label = { Text(metric.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (series == null) {
                Text(
                    text = "Sem carga registrada para exibir neste gráfico.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                ProgressLineChart(
                    series = series,
                    description = "Gráfico de ${selectedMetric.label} de ${selectedExercise.exerciseName}. " +
                        series.description,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )
            }
        }
    }
}

/** Dados do gráfico já normalizados: x e y em 0..1, com y crescendo para cima. */
private class ChartSeries(
    val xFractions: FloatArray,
    val yFractions: FloatArray,
    /** Rótulos do eixo Y, de baixo para cima. */
    val gridLabels: List<String>,
    /** Índice do ponto e texto, em ordem de prioridade: último, máximo, mínimo. */
    val valueLabels: List<Pair<Int, String>>,
    /** Índice do ponto e data, em ordem de prioridade: primeira, última, intermediárias. */
    val dateLabels: List<Pair<Int, String>>,
    val description: String
)

/** Retorna null quando não há nenhum valor positivo para a métrica. */
private fun buildChartSeries(
    points: List<ExerciseSessionPoint>,
    metric: ProgressMetric
): ChartSeries? {
    val values = points.map { metric.valueOf(it) }
    val min = values.minOrNull() ?: return null
    val max = values.max()
    if (max <= 0.0) return null

    // Valores todos iguais (ou ponto único) ganham uma folga artificial, evitando divisão por zero.
    val padding = if (max > min) (max - min) * 0.15 else max * 0.1
    val axisMin = (min - padding).coerceAtLeast(0.0)
    val axisRange = max + padding - axisMin

    val start = points.first().sessionStartedAt
    val timeSpan = points.last().sessionStartedAt - start
    val xFractions = FloatArray(points.size) { i ->
        if (timeSpan > 0L) {
            ((points[i].sessionStartedAt - start).toDouble() / timeSpan).toFloat()
        } else {
            0.5f
        }
    }

    val lastIndex = points.lastIndex
    val maxIndex = values.indexOfLast { it == max }
    val minIndex = values.indexOfLast { it == min }

    val zone = ZoneId.systemDefault()
    val dates = listOf(
        0,
        lastIndex,
        xFractions.indexNearestTo(1f / 3f),
        xFractions.indexNearestTo(2f / 3f)
    ).distinct().map { it to Instant.ofEpochMilli(points[it].sessionStartedAt).atZone(zone) }
    val dateFormatter =
        if (dates.distinctBy { it.second.year }.size > 1) shortDateWithYearFormatter else shortDateFormatter

    return ChartSeries(
        xFractions = xFractions,
        yFractions = FloatArray(values.size) { ((values[it] - axisMin) / axisRange).toFloat() },
        gridLabels = List(GRID_LINES) { formatNumber(axisMin + axisRange * it / (GRID_LINES - 1)) },
        valueLabels = listOf(lastIndex, maxIndex, minIndex).distinct().map { it to formatNumber(values[it]) },
        dateLabels = dates.map { (index, date) -> index to date.format(dateFormatter) }
            .distinctBy { it.second },
        description = "${points.size} sessões. Máximo ${formatKg(max)}, mínimo ${formatKg(min)}, " +
            "último ${formatKg(values.last())}."
    )
}

private fun FloatArray.indexNearestTo(target: Float): Int = indices.minBy { abs(this[it] - target) }

@Composable
private fun ProgressLineChart(
    series: ChartSeries,
    description: String,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val valueTextColor = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surface
    val axisStyle = MaterialTheme.typography.labelSmall
    val valueStyle = MaterialTheme.typography.labelMedium

    // Textos medidos fora do desenho; os Paths são reaproveitados entre frames.
    val textMeasurer = rememberTextMeasurer()
    val gridTexts = remember(series, textMeasurer, axisStyle) {
        series.gridLabels.map { textMeasurer.measure(it, axisStyle) }
    }
    val dateTexts = remember(series, textMeasurer, axisStyle) {
        series.dateLabels.map { (index, text) -> index to textMeasurer.measure(text, axisStyle) }
    }
    val valueTexts = remember(series, textMeasurer, valueStyle) {
        series.valueLabels.map { (index, text) -> index to textMeasurer.measure(text, valueStyle) }
    }
    val linePath = remember { Path() }
    val areaPath = remember { Path() }

    Canvas(modifier = modifier.semantics { contentDescription = description }) {
        val gap = 6.dp.toPx()
        val plot = Rect(
            left = (gridTexts.maxOfOrNull { it.size.width } ?: 0) + gap * 2,
            top = (valueTexts.maxOfOrNull { it.second.size.height } ?: 0) + gap,
            right = size.width - gap * 2,
            bottom = size.height - (dateTexts.maxOfOrNull { it.second.size.height } ?: 0) - gap
        )
        if (plot.width <= 0f || plot.height <= 0f) return@Canvas

        fun pointAt(index: Int) = Offset(
            x = plot.left + plot.width * series.xFractions[index],
            y = plot.bottom - plot.height * series.yFractions[index]
        )

        gridTexts.forEachIndexed { i, text ->
            val y = plot.bottom - plot.height * i / (GRID_LINES - 1)
            drawLine(gridColor, Offset(plot.left, y), Offset(size.width, y), 1.dp.toPx())
            drawText(
                textLayoutResult = text,
                color = axisTextColor,
                topLeft = Offset(plot.left - gap * 2 - text.size.width, y - text.size.height / 2f)
            )
        }

        val lastIndex = series.xFractions.lastIndex
        if (lastIndex > 0) {
            linePath.rewind()
            areaPath.rewind()
            val first = pointAt(0)
            linePath.moveTo(first.x, first.y)
            areaPath.moveTo(first.x, plot.bottom)
            areaPath.lineTo(first.x, first.y)
            for (i in 1..lastIndex) {
                val point = pointAt(i)
                linePath.lineTo(point.x, point.y)
                areaPath.lineTo(point.x, point.y)
            }
            areaPath.lineTo(pointAt(lastIndex).x, plot.bottom)
            areaPath.close()
            drawPath(areaPath, lineColor, alpha = 0.16f)
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        for (i in 0..lastIndex) {
            drawCircle(lineColor, radius = 2.5.dp.toPx(), center = pointAt(i))
        }
        valueTexts.forEach { (index, _) ->
            val center = pointAt(index)
            drawCircle(surfaceColor, radius = 7.dp.toPx(), center = center)
            drawCircle(lineColor, radius = 5.dp.toPx(), center = center)
        }

        val bounds = Rect(plot.left, 0f, size.width, plot.bottom)
        val placedValues = ArrayList<Rect>(valueTexts.size)
        valueTexts.forEach { (index, text) ->
            val rect = placeValueLabel(pointAt(index), text, 9.dp.toPx(), bounds, placedValues)
                ?: return@forEach
            placedValues += rect
            drawRoundRect(
                color = surfaceColor,
                topLeft = rect.topLeft,
                size = Size(rect.width, rect.height),
                cornerRadius = CornerRadius(4.dp.toPx()),
                alpha = 0.8f
            )
            drawText(text, color = valueTextColor, topLeft = rect.topLeft)
        }

        val placedDates = ArrayList<Rect>(dateTexts.size)
        dateTexts.forEach { (index, text) ->
            val width = text.size.width.toFloat()
            val left = (pointAt(index).x - width / 2f).coerceAtMost(size.width - width).coerceAtLeast(0f)
            val rect = Rect(Offset(left, plot.bottom + gap), Size(width, text.size.height.toFloat()))
            if (placedDates.none { it.inflate(gap).overlaps(rect) }) {
                placedDates += rect
                drawText(text, color = axisTextColor, topLeft = rect.topLeft)
            }
        }
    }
}

/**
 * Tenta acima, abaixo, à esquerda e à direita do ponto, sem sair da área nem cobrir outro rótulo.
 * Retorna null se nada couber (o valor continua na lista de sessões e na descrição acessível).
 */
private fun placeValueLabel(
    point: Offset,
    text: TextLayoutResult,
    distance: Float,
    bounds: Rect,
    placed: List<Rect>
): Rect? {
    val width = text.size.width.toFloat()
    val height = text.size.height.toFloat()
    val centeredLeft = (point.x - width / 2f).coerceAtMost(bounds.right - width).coerceAtLeast(bounds.left)
    val candidates = arrayOf(
        Offset(centeredLeft, point.y - distance - height),
        Offset(centeredLeft, point.y + distance),
        Offset(point.x - distance - width, point.y - height / 2f),
        Offset(point.x + distance, point.y - height / 2f)
    )
    return candidates.asSequence()
        .map { Rect(it, Size(width, height)) }
        .firstOrNull { rect ->
            rect.left >= bounds.left && rect.right <= bounds.right &&
                rect.top >= bounds.top && rect.bottom <= bounds.bottom &&
                placed.none { it.overlaps(rect) }
        }
}

@Composable
private fun SessionPointCard(point: ExerciseSessionPoint, modifier: Modifier = Modifier) {
    val date = remember(point.sessionStartedAt) {
        Instant.ofEpochMilli(point.sessionStartedAt)
            .atZone(ZoneId.systemDefault())
            .format(fullDateFormatter)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (point.workingSetsCount == 1) "1 série" else "${point.workingSetsCount} séries",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SessionMetric("Carga máx.", formatKgOrDash(point.maxWeightKg), Modifier.weight(1f))
                SessionMetric("1RM est.", formatKgOrDash(point.bestEstimated1RmKg), Modifier.weight(1f))
                SessionMetric("Volume", formatKgOrDash(point.totalVolumeKg), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SessionMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatWorkouts(count: Int): String = if (count == 1) "1 treino" else "$count treinos"

private fun formatNumber(value: Double, fractionDigits: Int = 1): String =
    NumberFormat.getNumberInstance(ptBr).apply { maximumFractionDigits = fractionDigits }.format(value)

private fun formatKg(value: Double, fractionDigits: Int = 1): String =
    "${formatNumber(value, fractionDigits)} kg"

private fun formatKgOrDash(value: Double): String = if (value > 0.0) formatKg(value) else "—"
