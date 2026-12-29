package com.wearfit.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import com.wearfit.app.ui.theme.SecondarySteel
import com.wearfit.app.ui.theme.SportCoral

private val base = Color(0xFF242B37)
private val contour = Color(0xFF364152)
private val outline = Stroke(.42f)

private fun regions(raw: String): List<String> =
    when (val key = ExerciseCatalogFormatter.normalizeForSearch(raw).replace(' ', '-')) {
        "" -> emptyList()
        "pernas", "inferiores" -> listOf("quadriceps", "isquiotibiais", "adutores", "abdutores", "panturrilhas")
        "costas" -> listOf("dorsais", "meio-das-costas", "trapezio")
        "bracos" -> listOf("biceps", "triceps", "antebracos")
        "posteriores", "posterior", "posterior-de-coxa" -> listOf("isquiotibiais")
        "gluteo" -> listOf("gluteos")
        "peitoral", "peitorais" -> listOf("peito")
        "abdomen", "abdominal", "core" -> listOf("abdominais")
        "lombar" -> listOf("inferior-das-costas")
        "panturrilha" -> listOf("panturrilhas")
        "ombro", "deltoides" -> listOf("ombros")
        "dorsal" -> listOf("dorsais")
        else -> listOf(key)
    }

@Composable
fun BodyMuscleMap(
    primaryMuscles: Set<String>,
    secondaryMuscles: Set<String> = emptySet(),
    showBothViews: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = remember(primaryMuscles, secondaryMuscles) {
        buildMap {
            for (label in secondaryMuscles) for (key in regions(label)) put(key, SecondarySteel)
            for (label in primaryMuscles) for (key in regions(label)) put(key, SportCoral)
        }
    }
    val description = remember(primaryMuscles, secondaryMuscles) {
        "Principais: ${primaryMuscles.joinToString()}. Secundários: ${secondaryMuscles.joinToString()}"
    }
    MuscleDiagram(colors, showBothViews, description, modifier)
}

@Composable
fun WeeklyMuscleHeatmap(muscleIntensities: Map<String, Float>, modifier: Modifier = Modifier) {
    val levels = remember(muscleIntensities) {
        buildMap<String, Float> {
            for ((label, value) in muscleIntensities) {
                if (!value.isFinite()) continue
                for (key in regions(label)) put(key, maxOf(get(key) ?: 0f, value.coerceIn(0f, 1f)))
            }
        }
    }
    val colors = remember(levels) { levels.mapValues { lerp(base, SportCoral, it.value) } }
    val description = remember(levels) {
        levels.entries.joinToString(prefix = "Intensidade semanal: ") {
            "${ExerciseCatalogFormatter.formatMuscleLabel(it.key)} ${(100 * it.value).toInt()}%"
        }
    }
    MuscleDiagram(colors, true, description, modifier)
}

private class Region(val name: String, data: String) {
    val path: Path = PathParser().parsePathString(data).toPath()
}

// One half of a 46 × 114 figure. The two sides share the same contours.
private fun anatomy(back: Boolean) = buildList {
    fun part(name: String, data: String) { add(Region(name, data)) }
    part("", "M23 12H20Q21 16 14 18Q7 19 8 28L5 40Q2 44 2 53L1 60Q3 64 5 58L6 52L11 41L14 32Q18 41 14 49Q10 60 15 78Q12 84 16 101L16 106L12 111Q12 114 20 112L21 103L21 79L23 59Z")
    part("pescoco", "M20 12H23V19L18 17Q21 16 20 12Z")
    part("ombros", "M15 19Q8 19 8 29Q14 28 15 19Z")
    part(if (back) "triceps" else "biceps", "M9 29L13.6 27Q14 36 7 40Q6 37 9 29Z")
    part("antebracos", "M6 40Q11 40 6 49L3 54Q2 46 6 40Z")
    part("panturrilhas", if (back) "M16 80Q22 78 20 93L18 100Q13 90 16 80Z" else "M15 80Q19 81 17 94L17 99Q13 88 15 80Z")
    if (back) {
        part("trapezio", "M22.8 15L14 19L19 22L22.8 31Z")
        part("meio-das-costas", "M15 20L19 22L22.6 32Q17 31 14 27Z")
        part("dorsais", "M14 28Q18 32 22.4 33L19 42Q16 39 14 28Z")
        part("inferior-das-costas", "M22.7 33L19 42L16 40L16 46L22.7 48Z")
        part("gluteos", "M15 47Q22 44 22.7 51V57Q19 61 13 57Q12 53 15 47Z")
        part("isquiotibiais", "M13 58Q18 61 22.6 59L20 77L18 73L16 77Q13 70 13 58Z")
    } else {
        part("peito", "M22.7 21Q15 18 14 28Q18 32 22.7 29Z")
        part("abdominais", "M22.7 31H17L18 35H22.7ZM22.7 36H18V40H22.7ZM22.7 41H18L22.7 50ZM16 34L17 42L20 48L16 46Z")
        part("abdutores", "M15 47L18 51L13 61Q12 53 15 47Z")
        part("adutores", "M18 51L22.8 55L21 68Z")
        part("quadriceps", "M17 52Q11 60 14 69L17 76Q20 62 17 52ZM18 54Q23 68 20 76L18 73Z")
    }
}

@Composable
private fun MuscleDiagram(colors: Map<String, Color>, both: Boolean, description: String, modifier: Modifier) {
    val front = remember { anatomy(false) }
    val rear = remember { anatomy(true) }
    val head = remember { Region("", "M18 8Q17 1 23 1Q29 1 28 8Q27 15 23 15Q19 15 18 8Z").path }
    val preferRear = remember(colors) {
        rear.any { colors[it.name] == SportCoral && front.none { f -> f.name == it.name } }
    }
    Canvas(modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }) {
        val width = if (both) 96f else 46f
        val scale = minOf(size.width / width, size.height / 114f)
        if (scale <= 0f) return@Canvas
        withTransform({
            translate(center.x - width * scale / 2, center.y - 57 * scale)
            scale(scale, scale, Offset.Zero)
        }) {
            repeat(if (both) 2 else 1) { view ->
                val parts = if (view == 1 || (!both && preferRear)) rear else front
                withTransform({ translate(view * 50f, 0f) }) {
                    repeat(2) { side ->
                        withTransform({ if (side == 1) scale(-1f, 1f, Offset(23f, 0f)) }) {
                            for (index in parts.indices) {
                                val part = parts[index]
                                drawPath(part.path, colors[part.name] ?: base)
                                drawPath(part.path, contour, style = outline)
                            }
                        }
                    }
                    drawPath(head, base)
                    drawPath(head, contour, style = outline)
                }
            }
        }
    }
}
