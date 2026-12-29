package com.wearfit.app.ui.components

import com.wearfit.app.ui.theme.rememberReducedMotionEnabled
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter.normalizeForSearch
import com.wearfit.app.ui.components.MovementPattern.*
import com.wearfit.app.ui.theme.GraphiteHairline
import com.wearfit.app.ui.theme.MutedSlate
import com.wearfit.app.ui.theme.SportCoral
import kotlin.math.*

enum class MovementPattern {
    HIP_THRUST, BENCH_PRESS, SQUAT, DEADLIFT_HINGE, OVERHEAD_PRESS, LAT_PULLDOWN,
    ROW, BICEP_CURL, TRICEP_EXTENSION, LATERAL_RAISE, LEG_EXTENSION_CURL, CORE_CRUNCH
}

object MovementPatternMapper {
    fun resolve(exerciseName: String, primaryMuscle: String = "", equipment: String = ""): MovementPattern {
        val name = normalizeForSearch(exerciseName.replace('-', ' '))
        val muscle = normalizeForSearch(primaryMuscle.replace('-', ' '))
        val gear = normalizeForSearch(equipment)
        fun has(vararg terms: String) = terms.any { name.contains(it) }
        return when {
            has("hip thrust", "elevacao pelvica", "ponte de glute", "ponte para glute", "glute bridge",
                "elevacao de quadril", "elevacao do quadril", "coice", "extensao de quadril") -> HIP_THRUST
            has("agach", "squat", "leg press", "bulgar", "afundo", "avanco", "passada", "lunge", "subida no") -> SQUAT
            has("stiff", "terra", "bom dia", "good morning", "deadlift", "rdl", "swing", "hiperextensao") -> DEADLIFT_HINGE
            has("abdom", "prancha", "crunch", "sit up", "flexao lateral", "rotacao de tronco", "russian twist",
                "elevacao de pernas", "elevacao das pernas", "elevacao de joelhos") -> CORE_CRUNCH
            has("flexao de joelho") && muscle == "abdominais" -> CORE_CRUNCH
            has("extensora", "extensao de perna", "extensao de joelho", "flexora", "flexao de perna", "flexao de quadril",
                "flexao de joelho", "leg curl", "abdutor", "adutor", "panturrilha", "abducao", "aducao") -> LEG_EXTENSION_CURL
            has("remada", "remo ", "face pull", "crucifixo invers", "crucifixo invert", "voador invers", "rear delt") -> ROW
            has("supino", "bench press", "crucifixo", "voador", "crossover", "peck deck", "flexao de braco") -> BENCH_PRESS
            has("rosca", "flexao de punho", "flexao de cotovelo", "biceps", "curl") -> BICEP_CURL
            has("triceps", "frances", "testa", "pushdown", "extensao de cotovelo", "mergulho") -> TRICEP_EXTENSION
            has("desenvolvimento", "militar", "arnold", "overhead press", "shoulder press", "push press") -> OVERHEAD_PRESS
            has("pulldown", "pull down", "puxada", "barra fixa", "pull up", "chin up", "pullover", "pull over") -> LAT_PULLDOWN
            has("elevacao lateral de perna") -> LEG_EXTENSION_CURL
            has("elevacao lateral", "elevacao frontal", "elevacao posterior", "elevacao de ombro") -> LATERAL_RAISE
            has("flexao", "flexoes", "push up") -> BENCH_PRESS
            muscle.contains("glute") -> HIP_THRUST
            muscle.contains("peito") -> BENCH_PRESS
            muscle.contains("lombar") || muscle.contains("inferior das costas") -> DEADLIFT_HINGE
            muscle.contains("isquiotib") || muscle.contains("posterior") ->
                if (gear == "maquina") LEG_EXTENSION_CURL else DEADLIFT_HINGE
            muscle.contains("dorsa") -> LAT_PULLDOWN
            muscle.contains("costas") || muscle.contains("trapezio") -> ROW
            muscle.contains("triceps") -> TRICEP_EXTENSION
            muscle.contains("biceps") || muscle.contains("antebraco") -> BICEP_CURL
            muscle.contains("ombro") || muscle.contains("deltoide") -> LATERAL_RAISE
            muscle.contains("abdom") || muscle == "core" || muscle == "pescoco" -> CORE_CRUNCH
            muscle.contains("dutor") || muscle.contains("panturrilha") -> LEG_EXTENSION_CURL
            else -> SQUAT
        }
    }
}

@Composable
fun ExerciseMotionPlayer(
    exerciseName: String,
    muscleGroup: String,
    primaryMuscles: Set<String> = emptySet(),
    secondaryMuscles: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val primary = remember(primaryMuscles, muscleGroup) { primaryMuscles.ifEmpty { setOf(muscleGroup) } }
    val machine = remember(exerciseName, primary) {
        MachineMovementMapper.resolveOrNull(exerciseName, primary.first())
    }
    val variant = remember(exerciseName, primary) {
        if (machine == null) ExtendedMovementMapper.resolveOrNull(exerciseName, primary.first()) else null
    }
    val pattern = remember(exerciseName, primary) { MovementPatternMapper.resolve(exerciseName, primary.first()) }
    val reduced = rememberReducedMotionEnabled()
    var paused by rememberSaveable(exerciseName, reduced) { mutableStateOf(reduced) }
    var elapsed by remember(exerciseName) { mutableLongStateOf(0L) }
    LaunchedEffect(exerciseName, paused) {
        if (paused) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                elapsed = (elapsed + now - last) % 4_000_000_000L
                last = now
            }
        }
    }
    val phase by remember(exerciseName) {
        derivedStateOf {
            when (elapsed / 1_000_000L) {
                in 0L..1999L -> "DESCIDA · 2 s"
                in 2500L..3499L -> "SUBIDA · 1 s"
                else -> "PAUSA · 0,5 s"
            }
        }
    }
    val figure = remember { Figure() }
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.fillMaxWidth().background(Color(0xFF0F131A), shape)
        .padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(phase, Modifier.weight(1f), color = SportCoral, style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { paused = !paused }) {
                Text(if (paused) "Retomar" else "Pausar", color = MutedSlate)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(2.5.dp)) {
            drawRect(GraphiteHairline)
            drawRect(SportCoral, size = size.copy(width = size.width * (elapsed / 4_000_000_000f)))
        }
        Row(Modifier.padding(bottom = 12.dp).height(178.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.weight(3f).fillMaxHeight().semantics { contentDescription = exerciseName }) {
                val floor = size.height * .94f
                drawLine(GraphiteHairline, Offset(0f, floor), Offset(size.width, floor), 1.dp.toPx())
                val seconds = elapsed / 1_000_000_000f
                val progress = when {
                    seconds < 2f -> seconds / 2
                    seconds < 2.5f -> 1f
                    seconds < 3.5f -> 3.5f - seconds
                    else -> 0f
                }
                val depth = .5f - .5f * cos(PI.toFloat() * progress)
                when {
                    machine != null -> drawMachineMovement(machine, 1f - depth)
                    variant != null -> drawExtendedMovement(variant, 1f - depth)
                    else -> with(figure) { render(pattern, depth) }
                }
            }
            BodyMuscleMap(primary, secondaryMuscles, false, Modifier.weight(1f).fillMaxHeight(.86f))
        }
    }
}

private val light = Color(0xFFD5DBE2)
private val mid = Color(0xFF9BA6B5)
private val dark = Color(0xFF535F70)
private val plate = Color(0xFF232A35)
private val rim = Stroke(1.4f)

private fun Offset.polar(angle: Float, length: Float) =
    this + Offset(cos(angle), sin(angle)) * length

// Intersection of the circles centered on the two constrained ends of a limb.
private fun joint(start: Offset, end: Offset, upper: Float, lower: Float, side: Float): Offset {
    val delta = end - start
    val distance = delta.getDistance().coerceAtLeast(.001f)
    val along = ((upper * upper + distance * distance - lower * lower) / (2 * distance))
        .coerceIn(-upper, upper)
    val height = sqrt(max(0f, upper * upper - along * along))
    return start + (delta * along + Offset(-delta.y, delta.x) * (side * height)) / distance
}

private inline fun DrawScope.segment(a: Offset, b: Offset, length: Float, draw: DrawScope.() -> Unit) {
    val delta = b - a
    withTransform({
        translate(a.x, a.y)
        rotate(atan2(delta.y, delta.x) * 180f / PI.toFloat(), Offset.Zero)
        scale(delta.getDistance() / length, 1f, Offset.Zero)
    }, draw)
}

private fun DrawScope.bench(x: Float, y: Float, width: Float) {
    repeat(2) {
        val leg = x + if (it == 0) 9f else width - 9f
        drawLine(dark, Offset(leg, y), Offset(leg, 130f), 5f)
        drawLine(dark, Offset(leg - 9, 130f), Offset(leg + 9, 130f), 5f)
    }
    drawRoundRect(dark, Offset(x, y), Size(width, 10f), CornerRadius(4f))
    drawLine(mid, Offset(x + 4, y + 2), Offset(x + width - 4, y + 2), 1f)
}

private fun DrawScope.weight(p: Offset, radius: Float) {
    drawCircle(dark, radius, p - Offset(radius * .35f, 1f))
    drawCircle(plate, radius, p)
    drawCircle(mid, radius, p, style = rim)
    drawCircle(dark, radius * .73f, p, style = rim)
    drawCircle(light, radius * .32f, p)
    drawCircle(dark, radius * .15f, p)
}

private class Figure {
    private fun path(data: String) = PathParser().parsePathString(data).toPath()
    private val thigh = path("M-6 -6Q6 -13 23 -9Q34 -6 44 -5Q51 -3 48 3Q46 6 39 5Q20 10 5 10Q-10 9 -6 -6Z")
    private val quad = path("M4 -8Q20 -13 41 -4Q36 2 26 1Q11 0 4 -8Z")
    private val hamstring = path("M1 7Q23 14 42 4Q21 -1 1 7Z")
    private val shin = path("M-3 -4Q2 -6 10 -4L44 -2.7L45 3Q33 3 24 6Q12 10 4 5Q-4 4 -3 -4Z")
    private val calf = path("M4 4Q15 10 29 3Q13 5 4 0Z")
    private val shoe = path("M-4 -4Q2 -1 5 -4L12 0Q21 1 19 6H-6Q-7 1 -4 -4Z")
    private val face = path("M-22 7Q-31 4 -28 -6Q-26 -12 -19 -11L-16 -14L-15 -11L-10 -10Q-7 -6 -12 2L-17 7Z")
    private val hair = path("M-12 4Q-14 10 -23 8Q-34 5 -29 -7L-26 -12Q-21 -11 -21 -6L-19 -2Q-23 2 -17 2Z")
    private val torso = path("M-6 4Q-11 -10 4 -13Q14 -17 25 -11Q33 -8 46 -9L55 -8L55 9Q36 5 26 7Q-1 14 -6 4Z")
    private val back = path("M0 6Q17 4 22 -6Q29 1 44 1L44 6Q26 5 17 9Z")
    private val chest = path("M2 -9Q12 -17 24 -10Q22 -2 9 -2Z")
    private val pelvis = path("M40 -9Q63 -14 65 1Q65 14 49 11L41 7Z")
    private val glute = path("M43 6Q46 -5 53 -6Q63 -4 64 3Q63 13 51 11Q46 10 43 6Z")
    private val arm = path("M-6 1Q-7 -9 6 -7Q17 -4 24 -4L34 -3Q39 2 32 4L18 6Q-5 11 -6 1Z")
    private val forearm = path("M-3 -2Q2 -7 14 -4L30 -2.5L32 3L17 4Q-5 7 -3 -2Z")
    private val halfChest = path("M0 -5Q24 -10 22 6L13 34L15 54H0Z")
    private val pec = path("M1 0Q20 -6 19 12Q17 18 1 15Z")

    private fun DrawScope.leg(h: Offset, k: Offset, a: Offset, pattern: MovementPattern, hot: Color, far: Boolean) {
        segment(h, k, 45f) {
            drawPath(thigh, if (far) dark else mid)
            if (!far) {
                drawPath(quad, if (pattern == SQUAT || pattern == LEG_EXTENSION_CURL) hot else light)
                if (pattern == DEADLIFT_HINGE) drawPath(hamstring, hot)
            }
        }
        segment(k, a, 44f) {
            drawPath(shin, if (far) dark else mid)
            drawPath(calf, dark)
        }
        withTransform({
            translate(a.x, a.y)
            if (pattern == LEG_EXTENSION_CURL) rotate(atan2(a.y - k.y, a.x - k.x) * 180f / PI.toFloat() - 90, Offset.Zero)
        }) {
            drawPath(shoe, if (far) dark else light)
            drawRect(dark, Offset(-6f, 3f), Size(25f, 3f))
        }
    }

    private fun DrawScope.arm(s: Offset, e: Offset, w: Offset, pattern: MovementPattern, hot: Color) {
        segment(s, e, 33f) {
            drawPath(arm, dark)
            drawLine(mid, Offset.Zero, Offset(30f, 0f), 8f, StrokeCap.Round)
            if (pattern == BICEP_CURL || pattern == TRICEP_EXTENSION) {
                val y = if (pattern == BICEP_CURL) -4f else 4f
                drawOval(hot, Offset(5f, y - 3f), Size(22f, 6f))
            }
        }
        segment(e, w, 31f) { drawPath(forearm, light) }
        drawCircle(light, 4f, w)
    }

    fun DrawScope.render(pattern: MovementPattern, depth: Float) {
        val top = when (pattern) {
            BENCH_PRESS, HIP_THRUST, CORE_CRUNCH -> 0f
            LAT_PULLDOWN, OVERHEAD_PRESS, TRICEP_EXTENSION -> -86f
            LEG_EXTENSION_CURL -> -16f
            else -> -52f
        }
        val zoom = min(size.width / 200f, size.height / (140f - top))
        if (zoom <= 0f) return
        val hot = lerp(mid, SportCoral, .96f - .58f * depth)
        withTransform({
            translate(center.x - 100 * zoom, center.y - (140 + top) * zoom / 2)
            scale(zoom, zoom, Offset.Zero)
        }) {
            drawLine(dark, Offset(9f, 133f), Offset(191f, 133f), 1.4f)
            when (pattern) {
                LATERAL_RAISE, OVERHEAD_PRESS, LAT_PULLDOWN -> frontal(pattern, depth, hot)
                else -> profile(pattern, depth, hot)
            }
        }
    }

    private fun DrawScope.profile(pattern: MovementPattern, t: Float, hot: Color) {
        var hip = Offset(94f, 38f)
        var shoulder = hip - Offset(0f, 54f)
        var ankle = Offset(98f, 126f)
        var hand: Offset
        var elbow = Offset.Unspecified
        var load = Offset.Unspecified
        var plateRadius = 13f
        when (pattern) {
            HIP_THRUST -> {
                bench(11f, 91f, 47f)
                shoulder = Offset(51f, 82f)
                hip = shoulder.polar(.63f * t, 54f)
                ankle = Offset(150f, 126f)
                load = hip + Offset(3f, -11f)
                hand = load
            }
            BENCH_PRESS -> {
                bench(11f, 89f, 101f)
                shoulder = Offset(48f, 79f)
                hip = Offset(102f, 79f)
                ankle = Offset(145f, 126f)
                hand = Offset(49 + 15 * t * t, 16 + 49 * t)
                load = hand
                elbow = joint(shoulder, hand, 33 - 9 * t * t, 31f, 1f)
            }
            SQUAT -> {
                hip = Offset(97 - 28 * t, 38 + 54 * t)
                shoulder = hip.polar(-1.46f + .65f * t, 54f)
                load = shoulder - Offset(5f, 3f)
                hand = load + Offset(-3f, 2f)
                elbow = joint(shoulder, hand, 33f, 31f, -1f)
            }
            DEADLIFT_HINGE -> {
                hip = Offset(95 - 32 * t, 38 + 27 * t)
                shoulder = hip.polar(-1.4f + 1.21f * t, 54f)
                val x = 112f - shoulder.x
                hand = shoulder + Offset(x, sqrt(64 * 64 - x * x))
                load = hand
            }
            ROW -> {
                hip = Offset(68f, 53f)
                shoulder = hip.polar(-.55f, 54f)
                hand = shoulder + Offset(-21 + 28 * t, 29 + 34 * t)
                load = hand
            }
            BICEP_CURL -> {
                elbow = shoulder + Offset(5f, 32f)
                hand = elbow.polar(-1.12f + 2.55f * t, 31f)
                load = hand
                plateRadius = 8f
            }
            TRICEP_EXTENSION -> {
                elbow = shoulder + Offset(10f, -31f)
                hand = elbow.polar(-1.61f - 2.08f * t, 31f)
                load = hand
                plateRadius = 8f
            }
            LEG_EXTENSION_CURL -> {
                bench(39f, 91f, 69f)
                hip = Offset(62f, 82f)
                shoulder = hip - Offset(6f, 53.7f)
                ankle = (hip + Offset(45f, 0f)).polar(.04f + 1.53f * t, 44f)
                load = ankle - Offset(0f, 3f)
                plateRadius = 7f
                hand = hip + Offset(12f, 5f)
            }
            CORE_CRUNCH -> {
                hip = Offset(101f, 121f)
                shoulder = hip.polar(-PI.toFloat() + .07f + .76f * (1 - t), 54f)
                ankle = Offset(162f, 126f)
                hand = shoulder + Offset(18f, -12f)
                elbow = joint(shoulder, hand, 29f, 27f, -1f)
            }
            else -> return
        }
        val knee = if (pattern == LEG_EXTENSION_CURL) hip + Offset(45f, 0f)
            else joint(hip, ankle, 45f, 44f, -1f)
        val shift = Offset(-6f, -3f)
        leg(hip + shift, knee + shift, ankle + shift, pattern, hot, true)
        leg(hip, knee, ankle, pattern, hot, false)
        segment(shoulder, hip, 54f) {
            drawLine(mid, Offset.Zero, Offset(-14f, 0f), 10f)
            drawPath(face, light)
            drawPath(hair, dark)
            drawPath(torso, light)
            drawPath(back, if (pattern == ROW) hot else mid)
            drawPath(chest, if (pattern == BENCH_PRESS) hot else mid)
            if (pattern == CORE_CRUNCH) drawOval(hot, Offset(23f, -9f), Size(20f, 7f))
            drawPath(pelvis, dark)
            if (pattern == HIP_THRUST || pattern == SQUAT || pattern == DEADLIFT_HINGE) drawPath(glute, hot)
        }
        if (elbow == Offset.Unspecified) elbow = joint(shoulder, hand, 33f, 31f, 1f)
        arm(shoulder, elbow, hand, pattern, hot)
        if (load != Offset.Unspecified) weight(load, plateRadius)
    }

    private fun DrawScope.frontal(pattern: MovementPattern, t: Float, hot: Color) {
        val pull = pattern == LAT_PULLDOWN
        val y = if (pull) 26f else -15f
        if (pull) {
            bench(73f, 90f, 54f)
            drawLine(dark, Offset(100f, -76f), Offset(100f, 130f), 6f)
            drawCircle(mid, 6f, Offset(100f, -76f))
        }
        withTransform({ translate(100f, y) }) {
            drawLine(mid, Offset.Zero, Offset(0f, -14f), 11f)
            drawOval(light, Offset(-10f, -30f), Size(20f, 21f))
            drawRoundRect(dark, Offset(-10f, -31f), Size(20f, 8f), CornerRadius(4f))
            repeat(2) { side ->
                withTransform({ if (side == 1) scale(-1f, 1f, Offset.Zero) }) {
                    val hip = Offset(8f, 54f)
                    val knee = Offset(if (pull) 22f else 13f, if (pull) 60f else 98f)
                    val ankle = Offset(20f, 126 - y)
                    drawLine(mid, hip, knee, 15f, StrokeCap.Round)
                    drawLine(mid, knee, ankle, 9f, StrokeCap.Round)
                    drawLine(light, ankle, ankle + Offset(8f, 2f), 8f, StrokeCap.Round)
                    drawPath(halfChest, light)
                    drawPath(pec, mid)
                    if (pull) drawOval(hot, Offset(12f, 7f), Size(7f, 24f))
                    drawRect(dark, Offset(0f, 43f), Size(16f, 14f))
                    val s = Offset(20f, 2f)
                    val hand: Offset
                    val elbow: Offset
                    when (pattern) {
                        LATERAL_RAISE -> {
                            elbow = s.polar(.05f + 1.39f * t, 33f)
                            hand = elbow.polar(-.12f + 1.51f * t, 31f)
                        }
                        OVERHEAD_PRESS -> {
                            hand = Offset(25 + 20 * t, -61 + 49 * t)
                            elbow = joint(s, hand, 33f, 31f, 1f)
                        }
                        else -> {
                            hand = Offset(47f, 8 - 63 * t)
                            elbow = joint(s, hand, 33f, 31f, 1f)
                            drawLine(mid, Offset(0f, hand.y - 6), hand, 3f)
                            drawLine(mid, Offset(0f, -76 - y), Offset(0f, hand.y - 6), 1.5f)
                        }
                    }
                    arm(s, elbow, hand, pattern, hot)
                    if (!pull) {
                        drawCircle(hot, 7f, s)
                        weight(hand, 7f)
                    }
                }
            }
        }
    }
}
