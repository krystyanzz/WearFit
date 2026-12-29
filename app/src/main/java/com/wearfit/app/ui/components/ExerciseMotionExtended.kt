package com.wearfit.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter.normalizeForSearch
import com.wearfit.app.ui.components.ExtendedMovementPattern.*
import com.wearfit.app.ui.theme.SportCoral
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class ExtendedMovementPattern {
    INCLINE_BENCH_PRESS, CHEST_FLY, PUSH_UP, LUNGE_SPLIT_SQUAT, LEG_PRESS, CALF_RAISE,
    HIP_ABDUCTION, FACE_PULL_REAR_DELT, SHRUG, DIP, PULL_UP, LEG_RAISE_CORE
}

object ExtendedMovementMapper {
    private val separators = Regex("[^\\p{L}\\p{N}\\p{M}]+")
    private val reverseFly = Regex("\\b(crucifixo|voador|peck? deck) .*?(inverso|invertido|reverso)\\b")

    fun resolveOrNull(
        exerciseName: String,
        primaryMuscle: String = "",
        equipment: String = ""
    ): ExtendedMovementPattern? {
        val name = normalizeForSearch(exerciseName.replace(separators, " "))
        val words = " $name "
        fun has(vararg phrases: String) = phrases.any { " $it " in words }
        return when {
            has("alongamento", "massagem", "mobilidade") -> null
            has("supino inclinado", "incline bench press", "incline dumbbell press") -> INCLINE_BENCH_PRESS
            has("face pull", "facepull", "reverse fly", "rear delt fly") ||
                reverseFly.containsMatchIn(name) -> FACE_PULL_REAR_DELT
            has("crucifixo", "voador", "peck deck", "pec deck", "butterfly", "chest fly") ||
                name.startsWith("crossover ") || name == "crossover" -> CHEST_FLY
            has("push up", "push ups", "pushup", "pushups", "flexao de bracos", "flexao de braco",
                "flexoes de bracos", "flexao inclinada", "flexao no banco", "flexao com apoio") ||
                name == "flexao" || name == "flexoes" ||
                (has("flexao", "flexoes") && normalizeForSearch(primaryMuscle) == "peito") -> PUSH_UP
            has("agachamento bulgaro", "split squat", "afundo", "afundos", "passada", "passadas",
                "lunge", "lunges", "avanco") -> LUNGE_SPLIT_SQUAT
            has("encolhimento", "shrug", "shrugs") || name == "trapezio" -> SHRUG
            has("panturrilha", "panturrilhas", "gemeos", "calf raise", "calf raises") -> CALF_RAISE
            has("leg press", "legpress") -> LEG_PRESS
            has("cadeira abdutora", "cadeira adutora", "abducao de quadril", "aducao de quadril",
                "abducao do quadril", "aducao do quadril", "abdutor de coxas", "adutor de coxas",
                "hip abduction", "hip adduction") ||
                (has("abdutora", "adutora") && normalizeForSearch(equipment) == "maquina") -> HIP_ABDUCTION
            has("elevacao de pernas", "elevacao das pernas", "abdominal infra", "prancha",
                "leg raise", "leg raises", "plank", "elevacao de joelhos quadril") -> LEG_RAISE_CORE
            has("paralelas", "mergulho", "dip", "dips") -> DIP
            has("barra fixa", "pull up", "chin up", "pullup", "chinup", "pull ups", "chin ups") -> PULL_UP
            else -> null
        }
    }
}

private val bone = Color(0xFFCBD5E1)
private val shade = Color(0xFF94A3B8)
private val steel = Color(0xFF334155)
private val pad = Color(0xFF1E2532)

/** The caller drives the frame clock. All coordinates below are in model space. */
fun DrawScope.drawExtendedMovement(pattern: ExtendedMovementPattern, contractionProgress: Float) {
    val t = contractionProgress.coerceIn(0f, 1f)
    val active = SportCoral.copy(alpha = .48f + .46f * t)
    val zoom = minOf(size.width / 240f, size.height / 220f)
    if (zoom <= 0f) return
    withTransform({
        translate(center.x - 120f * zoom, center.y - 110f * zoom)
        scale(zoom, zoom, Offset.Zero)
    }) {
        when (pattern) {
            INCLINE_BENCH_PRESS -> inclinePress(t, active)
            PUSH_UP -> floorPress(t, active)
            LUNGE_SPLIT_SQUAT -> splitSquat(t, active)
            LEG_PRESS -> sledPress(t, active)
            CALF_RAISE -> heelLift(t, active)
            DIP -> parallelDip(t, active)
            LEG_RAISE_CORE -> lyingRaise(t, active)
            CHEST_FLY, HIP_ABDUCTION, FACE_PULL_REAR_DELT, SHRUG, PULL_UP ->
                frontView(pattern, t, active)
        }
    }
}

// Equal-length two-link IK. The perpendicular sign selects the elbow/knee branch.
private fun hinge(a: Offset, b: Offset, length: Float, side: Float): Offset {
    val d = b - a
    val distance = d.getDistance().coerceAtLeast(.001f)
    val height = sqrt((length * length - distance * distance * .25f).coerceAtLeast(0f))
    return (a + b) * .5f + Offset(-d.y, d.x) * (side * height / distance)
}

private fun DrawScope.rod(a: Offset, b: Offset, width: Float, color: Color = steel) =
    drawLine(color, a, b, width, StrokeCap.Round)

private fun DrawScope.torso(hip: Offset, shoulder: Offset, head: Offset) {
    rod(shoulder, head, 10f, shade)
    rod(hip, shoulder, 22f, shade)
    rod(lerp(hip, shoulder, .49f), shoulder, 28f, bone)
    drawCircle(bone, 11f, head)
}

private fun DrawScope.arm(root: Offset, elbow: Offset, wrist: Offset, color: Color = bone) {
    rod(root, elbow, 11f, color)
    rod(elbow, wrist, 8f, color)
    drawCircle(color, 5f, wrist)
}

private fun DrawScope.leg(hip: Offset, knee: Offset, ankle: Offset, toe: Offset, color: Color = bone) {
    rod(hip, knee, 16f, color)
    rod(knee, ankle, 10f, color)
    rod(knee, lerp(knee, ankle, .44f), 13f, color)
    rod(ankle, toe, 8f, color)
}

private fun DrawScope.plate(center: Offset, radius: Float) {
    drawCircle(steel, radius, center)
    drawCircle(pad, radius * .72f, center)
    drawCircle(shade, radius * .24f, center)
}

private fun DrawScope.inclinePress(t: Float, active: Color) {
    val hip = Offset(125f, 142f)
    val shoulder = Offset(81f, 105f)
    val hand = Offset(106f - 23f * t, 94f - 44f * t)
    rod(Offset(47f, 96f), Offset(116f, 155f), 12f)
    rod(Offset(116f, 155f), Offset(160f, 155f), 12f)
    rod(Offset(120f, 160f), Offset(120f, 190f), 8f)
    rod(Offset(82f, 190f), Offset(155f, 190f), 6f)
    torso(hip, shoulder, Offset(64f, 88f))
    leg(hip, Offset(166f, 140f), Offset(177f, 188f), Offset(194f, 191f), shade)
    rod(shoulder + Offset(7f, -6f), shoulder + Offset(22f, 6f), 10f, active)
    arm(shoulder, hinge(shoulder, hand, 28f, 1f), hand, shade)
    plate(hand, 11f)
}

private fun DrawScope.floorPress(t: Float, active: Color) {
    val ankle = Offset(40f, 142f)
    val rise = 9f + 39f * t
    val axis = Offset(sqrt(148f * 148f - rise * rise), -rise)
    val hip = ankle + axis * .61f
    val shoulder = ankle + axis
    val hand = Offset(177f, 151f)
    rod(Offset(16f, 158f), Offset(224f, 158f), 4f)
    leg(hip, ankle + axis * .30f, ankle, Offset(34f, 153f), shade)
    torso(hip, shoulder, shoulder + axis * .17f)
    rod(shoulder + Offset(-16f, 8f), shoulder + Offset(1f, 7f), 10f, active)
    arm(shoulder, hinge(shoulder, hand, 29f, 1f), hand, shade)
    rod(hand, hand + Offset(12f, 1f), 7f, bone)
}

private fun DrawScope.splitSquat(t: Float, active: Color) {
    val hip = Offset(119f + 8f * t, 141f - 32f * t)
    val shoulder = hip + Offset(12f, -55f)
    val rear = Offset(54f, 152f)
    val front = Offset(158f, 194f)
    val knee = hinge(hip, front, 46f, -1f)
    rod(Offset(30f, 159f), Offset(68f, 159f), 10f)
    rod(Offset(46f, 162f), Offset(46f, 200f), 7f)
    rod(Offset(25f, 201f), Offset(201f, 201f), 4f)
    leg(hip, hinge(hip, rear, 46f, -1f), rear, Offset(38f, 151f), shade)
    torso(hip, shoulder, shoulder + Offset(4f, -24f))
    leg(hip, knee, front, front + Offset(17f, 1f))
    drawCircle(active, 11f, hip)
    rod(lerp(hip, knee, .23f), lerp(hip, knee, .79f), 10f, active)
    val hand = shoulder + Offset(23f, 3f)
    arm(shoulder, hinge(shoulder, hand, 27f, 1f), hand, shade)
}

private fun DrawScope.sledPress(t: Float, active: Color) {
    val hip = Offset(98f, 160f)
    val shoulder = Offset(56f, 120f)
    val rail = Offset(.7071f, -.7071f)
    val tangent = Offset(-rail.y, rail.x)
    val ankle = hip + rail * (53f + 38f * t)
    val sled = ankle + rail * 9f
    val knee = hinge(hip, ankle, 46f, -1f)
    rod(Offset(25f, 111f), Offset(90f, 176f), 14f)
    rod(Offset(90f, 176f), Offset(123f, 176f), 12f)
    rod(Offset(114f, 190f), Offset(218f, 86f), 7f)
    rod(sled - tangent * 31f, sled + tangent * 35f, 10f)
    plate(sled + tangent * 32f, 17f)
    torso(hip, shoulder, Offset(39f, 102f))
    leg(hip, knee, ankle, ankle - tangent * 18f)
    rod(lerp(hip, knee, .19f), lerp(hip, knee, .82f), 11f, active)
    arm(shoulder, hinge(shoulder, Offset(83f, 165f), 28f, 1f), Offset(83f, 165f), shade)
}

private fun DrawScope.heelLift(t: Float, active: Color) {
    val toe = Offset(136f, 195f)
    val angle = -.29f + 1.17f * t
    val ankle = toe - Offset(cos(angle), sin(angle)) * 21f
    val hip = ankle - Offset(0f, 88f)
    val shoulder = hip - Offset(0f, 51f)
    val knee = hinge(hip, ankle, 44.1f, -1f)
    rod(Offset(137f, 205f), Offset(176f, 205f), 12f)
    rod(Offset(144f, 214f), Offset(170f, 214f), 8f, pad)
    torso(hip, shoulder, shoulder - Offset(0f, 24f))
    leg(hip, knee, ankle, toe)
    rod(knee + Offset(-3f, 6f), lerp(knee, ankle, .64f) + Offset(-3f, 0f), 9f, active)
    val wrist = hip + Offset(8f, 3f)
    arm(shoulder, hinge(shoulder, wrist, 28f, 1f), wrist, shade)
    plate(wrist, 10f)
}

private fun DrawScope.parallelDip(t: Float, active: Color) {
    val hand = Offset(119f, 98f)
    val shoulder = Offset(140f - 16f * t, 84f - 40f * t)
    val hip = shoulder + Offset(-15f, 53f)
    val ankle = hip + Offset(-45f, 59f)
    for (x in 84..108 step 24) {
        rod(Offset(x.toFloat(), 104f), Offset(x.toFloat(), 206f), 6f, pad)
        rod(Offset(x - 8f, 102f), Offset(x + 42f, 102f), 8f)
    }
    leg(hip, hinge(hip, ankle, 43f, -1f), ankle, ankle + Offset(-15f, 1f), shade)
    torso(hip, shoulder, shoulder + Offset(6f, -24f))
    rod(shoulder + Offset(6f, 9f), shoulder + Offset(3f, 21f), 9f, active)
    val elbow = hinge(shoulder, hand, 28f, 1f)
    arm(shoulder, elbow, hand, shade)
    rod(lerp(shoulder, elbow, .2f), lerp(shoulder, elbow, .84f), 7f, active)
}

private fun DrawScope.lyingRaise(t: Float, active: Color) {
    val hip = Offset(107f, 162f)
    val shoulder = Offset(53f, 162f)
    val angle = .09f + 1.44f * t
    val ankle = hip + Offset(cos(angle), -sin(angle)) * 90f
    rod(Offset(12f, 179f), Offset(227f, 179f), 5f)
    torso(hip, shoulder, Offset(28f, 165f))
    leg(hip, hinge(hip, ankle, 45.3f, -1f), ankle, ankle + Offset(11f, -10f), shade)
    rod(Offset(81f, 155f), Offset(102f, 155f), 10f, active)
    val wrist = Offset(107f, 172f)
    arm(shoulder, hinge(shoulder, wrist, 27.5f, 1f), wrist, shade)
}

private fun DrawScope.frontView(pattern: ExtendedMovementPattern, t: Float, active: Color) {
    val seated = pattern == HIP_ABDUCTION
    val pulling = pattern == PULL_UP
    val facePull = pattern == FACE_PULL_REAR_DELT
    val y = when {
        pulling -> 80f - 43f * t
        seated -> 56f
        else -> 51f
    }
    val neck = Offset(120f, y)
    val hip = neck + Offset(0f, 53f)
    val pulley = Offset(120f, 10f)
    val knot = Offset(120f, 25f + 14f * t)
    when {
        seated -> {
            rod(Offset(120f, 114f), Offset(120f, 184f), 10f)
            rod(Offset(83f, 184f), Offset(157f, 184f), 9f)
            rod(Offset(81f, 119f), Offset(159f, 119f), 14f)
        }
        facePull -> {
            rod(pulley, knot, 3f)
            plate(pulley, 8f)
        }
        !pulling -> rod(Offset(65f, 199f), Offset(175f, 199f), 4f)
    }
    torso(hip, neck, neck - Offset(0f, if (pulling) 21f else 24f))
    // Draw the fixed bar in front of the head so the chin visibly clears it.
    if (pulling) rod(Offset(51f, 33f), Offset(189f, 33f), 7f)
    for (sign in -1..1 step 2) {
        val side = sign.toFloat()
        val root = hip + Offset(side * 8f, 0f)
        val shoulder = neck + Offset(side * 19f, if (pattern == SHRUG) -9f * t else 0f)
        rod(root, shoulder, 17f, bone)
        rod(shoulder, neck, 16f, bone)
        if (seated) {
            // Frontal projection of a horizontal thigh rotating away from the camera.
            val angle = .12f + 1.04f * t
            val knee = root + Offset(side * 48f * sin(angle), 23f * cos(angle))
            val ankle = knee + Offset(0f, 43f)
            val cushion = knee + Offset(side * 12f, 0f)
            rod(cushion, hip + Offset(0f, 49f), 6f)
            rod(cushion - Offset(0f, 9f), cushion + Offset(0f, 9f), 10f)
            leg(root, knee, ankle, ankle + Offset(side * 9f, 4f), shade)
            rod(root + Offset(side * 5f, -3f), lerp(root, knee, .63f), 11f, active)
        } else {
            val ankle = root + Offset(side * 10f, if (pulling) 73f else 88f)
            val knee = hinge(root, ankle, if (pulling) 37f else 44.5f, -side)
            leg(root, knee, ankle, ankle + Offset(side * 12f, 3f), shade)
        }
        when (pattern) {
            CHEST_FLY -> {
                val angle = 1.62f * t
                val elbow = shoulder + Offset(side * 29f * cos(angle), 5f + 6f * sin(angle))
                val hand = elbow + Offset(side * 27f * cos(angle + .47f), -6f)
                rod(neck + Offset(side * 5f, 8f), shoulder + Offset(0f, 6f), 11f, active)
                arm(shoulder, elbow, hand, shade)
                plate(hand, 7f)
            }
            HIP_ABDUCTION -> {
                val wrist = neck + Offset(side * 8f, 32f)
                arm(shoulder, hinge(shoulder, wrist, 25f, -side), wrist)
            }
            FACE_PULL_REAR_DELT -> {
                val hand = Offset(120f + side * (6f + 22f * t), 50f - 18f * t)
                val elbow = shoulder + Offset(side * (4f + 23f * t), 17f - 20f * t)
                rod(knot, hand, 3f)
                arm(shoulder, elbow, hand, shade)
                drawCircle(active, 8f, shoulder)
                drawCircle(steel, 4f, hand)
            }
            SHRUG -> {
                val hand = shoulder + Offset(side * 12f, 55f)
                rod(neck + Offset(side * 4f, -11f), shoulder, 9f, active)
                arm(shoulder, hinge(shoulder, hand, 28.2f, -side), hand, shade)
                plate(hand, 10f)
            }
            PULL_UP -> {
                val hand = Offset(120f + side * 46f, 33f)
                rod(shoulder + Offset(-side * 3f, 8f), root - Offset(0f, 14f), 11f, active)
                arm(shoulder, hinge(shoulder, hand, 28f, side), hand, shade)
            }
            else -> Unit
        }
    }
}
