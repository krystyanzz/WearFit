package com.wearfit.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter.normalizeForSearch
import com.wearfit.app.ui.components.MachineMovementPattern.*
import com.wearfit.app.ui.theme.SportCoral
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class MachineMovementPattern {
    CHEST_PRESS_MACHINE, SEATED_ROW_MACHINE, HACK_SQUAT_MACHINE, SMITH_SQUAT,
    LEG_EXTENSION_MACHINE, LYING_LEG_CURL_MACHINE, SEATED_LEG_CURL_MACHINE,
    CABLE_GLUTE_KICKBACK, CABLE_CROSSOVER, SHOULDER_PRESS_MACHINE,
    PREACHER_CURL_MACHINE, AB_CRUNCH_MACHINE,
    LAT_PULLDOWN_MACHINE, PEC_DECK_MACHINE, LEG_PRESS_45_MACHINE, CABLE_TRICEPS_PUSHDOWN
}

object MachineMovementMapper {
    private val punctuation = Regex("[^a-z0-9 ]+")

    fun resolveOrNull(
        exerciseName: String,
        primaryMuscle: String = "",
        equipment: String = ""
    ): MachineMovementPattern? {
        fun clean(value: String) = punctuation.replace(normalizeForSearch(value), " ").trim()
        val name = normalizeForSearch(clean(exerciseName))
        val gear = clean(equipment)
        val words = " $name "
        fun has(term: String) = " $term " in words
        fun starts(term: String) = name == term || name.startsWith("$term ")
        if (name == "rosca scott") return PREACHER_CURL_MACHINE
        val pushdown = starts("triceps") && !has("frances") && !has("testa") && !has("coice") &&
            (has("pulley") || has("polia") || has("corda") || has("pushdown"))
        if ((has("barra") && !pushdown) || has("halter") || has("halteres") || has("faixas") ||
            has("elastico") || has("livre") || gear in freeEquipment) return null
        if (has("smith")) return when (name) {
            "smith", "smith machine", "agachamento smith", "agachamento no smith",
            "agachamento na smith", "smith squat", "agachamento no smith machine",
            "agachamento smith machine" -> SMITH_SQUAT
            else -> null
        }
        val machine = has("maquina") || gear == "maquina" || has("articulada") || has("articulado")
        val cable = has("polia") || has("pulley") || has("cabo") || has("cabos") ||
            gear.contains("cabo") || gear == "polia"
        return when {
            pushdown -> CABLE_TRICEPS_PUSHDOWN
            starts("leg press") -> LEG_PRESS_45_MACHINE
            !has("fixa") && (starts("pulldown") || starts("puxada frontal") ||
                (starts("puxada") && (machine || cable))) -> LAT_PULLDOWN_MACHINE
            !has("inverso") && !has("invertido") && !has("reverso") &&
                (starts("voador") || starts("peck deck") || starts("pec deck") ||
                    (starts("crucifixo") && machine && !cable)) -> PEC_DECK_MACHINE
            starts("agachamento hack") || starts("hack") -> HACK_SQUAT_MACHINE
            starts("supino") && (machine || has("sentado")) -> CHEST_PRESS_MACHINE
            starts("remada") && !has("alta") && !has("curvada") && !has("pescoco") &&
                (machine || starts("remada baixa") || (cable && (has("sentada") ||
                    has("sentado") || has("baixa")))) -> SEATED_ROW_MACHINE
            starts("cadeira extensora") || starts("extensora") ||
                starts("extensao de pernas") -> LEG_EXTENSION_MACHINE
            starts("mesa flexora") || starts("flexora deitada") ||
                starts("flexao de pernas deitado") || starts("flexao de pernas deitada") ->
                LYING_LEG_CURL_MACHINE
            starts("cadeira flexora") || starts("flexora sentada") ||
                starts("flexao de pernas sentado") || starts("flexao de pernas sentada") ->
                SEATED_LEG_CURL_MACHINE
            cable && (starts("coice") || starts("gluteo") || starts("extensao de quadril")) &&
                !has("triceps") && !normalizeForSearch(primaryMuscle).contains("triceps") ->
                CABLE_GLUTE_KICKBACK
            name == "crossover" || name == "cross over" ||
                (cable && (starts("crossover") || starts("cross over") ||
                    (starts("crucifixo") && !has("inverso") && !has("invertido")))) -> CABLE_CROSSOVER
            starts("desenvolvimento") && (machine || cable) -> SHOULDER_PRESS_MACHINE
            starts("rosca scott") || starts("banco scott") ||
                (machine && (starts("rosca direta") || starts("rosca maquina") ||
                    starts("rosca na maquina") || name == "rosca")) -> PREACHER_CURL_MACHINE
            starts("maquina de abdominal") || (starts("abdominal") && (machine || cable) &&
                !has("infra") && !has("lateral")) -> AB_CRUNCH_MACHINE
            else -> null
        }
    }

    private val freeEquipment = setOf("barra", "barra w", "halteres", "halter", "faixas",
        "peso do corpo", "peso corporal", "kettlebell")
}

private val tube = Color(0xFF263042)
private val upholstery = Color(0xFF1A212E)
private val seam = Color(0xFF364152)
private val chrome = Color(0xFF76869C)
private val near = Color(0xFFCBD5E1)
private val far = Color(0xFF94A3B8)
private val depth = Offset(6f, -3f)

private fun polar(length: Float, angle: Float) = Offset(length * cos(angle), length * sin(angle))

// Equal-length two-link IK. The sign selects the side of the elbow or knee.
private fun joint(a: Offset, b: Offset, length: Float, side: Float): Offset {
    val d = b - a
    val height = sqrt((length * length - d.getDistanceSquared() / 4f).coerceAtLeast(0f))
    return (a + b) * .5f + Offset(-d.y, d.x) * (side * height / d.getDistance().coerceAtLeast(.01f))
}

private fun DrawScope.link(a: Offset, b: Offset, width: Float, color: Color = tube) =
    drawLine(color, a, b, width, StrokeCap.Round)

private fun DrawScope.pad(a: Offset, b: Offset, width: Float = 10f) {
    link(a, b, width, seam)
    link(a, b, width - 2.5f, upholstery)
}

private fun DrawScope.wheel(at: Offset, radius: Float = 5f) {
    drawCircle(chrome, radius, at)
    drawCircle(tube, radius * .76f, at)
    drawCircle(far, radius * .24f, at)
}

private fun DrawScope.stack(x: Float, t: Float, outlet: Offset, load: Offset) {
    val top = Offset(x, 19f)
    for (side in -1..1 step 2) {
        val rail = Offset(x + side * 14f, 16f)
        link(rail, rail.copy(y = 166f), 5f)
        val guide = Offset(x + side * 6f, 24f)
        link(guide, guide.copy(y = 161f), 1.6f, chrome)
    }
    link(Offset(x - 14f, 16f), Offset(x + 14f, 16f), 6f)
    link(top, Offset(x, 109f - t * 39f), 1.6f, far)
    repeat(10) { i ->
        val y = 159f - i * 6f - if (i >= 5) 39f * t else 0f
        link(Offset(x - 9f, y), Offset(x + 9f, y), 5f, if (i >= 5) chrome else seam)
        drawCircle(if (i == 5) SportCoral else upholstery, 1.35f, Offset(x, y))
    }
    val corner = Offset(outlet.x, top.y)
    link(top, corner, 5f)
    link(top, corner, 1.5f, far)
    link(corner, outlet, 1.5f, far)
    link(outlet, load, 1.5f, far)
    wheel(top)
    wheel(corner)
    if (corner != outlet) wheel(outlet)
}

private fun DrawScope.body(hip: Offset, shoulder: Offset, head: Offset, pattern: MachineMovementPattern) {
    val chest = lerp(hip, shoulder, .7f)
    link(hip, shoulder, 17f, far)
    link(chest, shoulder, 22f, near)
    link(shoulder, head, 9f, far)
    drawCircle(near, 10f, head)
    when (pattern) {
        CHEST_PRESS_MACHINE -> link(chest + Offset(7f, 0f), shoulder + Offset(7f, 4f), 8f, SportCoral)
        SEATED_ROW_MACHINE -> link(chest - Offset(8f, 0f), shoulder - Offset(7f, 0f), 8f, SportCoral)
        AB_CRUNCH_MACHINE -> link(lerp(hip, shoulder, .18f) + Offset(7f, 0f),
            lerp(hip, shoulder, .57f) + Offset(7f, 0f), 7f, SportCoral)
        HACK_SQUAT_MACHINE, SMITH_SQUAT, CABLE_GLUTE_KICKBACK ->
            drawCircle(SportCoral, 8f, hip - Offset(4f, 0f))
        else -> Unit
    }
}

private fun DrawScope.limb(a: Offset, joint: Offset, end: Offset, leg: Boolean = false,
                           color: Color = near) {
    val w = if (leg) 12f else 9f
    link(a, joint, w, color)
    link(joint, end, w - 2f, color)
    drawCircle(color, w * .48f, end)
}

private fun DrawScope.legs(hip: Offset, knee: Offset, ankle: Offset, toe: Offset, target: Float = 0f) {
    limb(hip + depth, knee + depth, ankle + depth, true, far)
    link(ankle + depth, toe + depth, 8f, far)
    limb(hip, knee, ankle, true)
    link(ankle, toe, 8f, near)
    if (target != 0f) {
        val d = knee - hip
        val shift = Offset(-d.y, d.x) * (target / d.getDistance())
        link(lerp(hip, knee, .19f) + shift, lerp(hip, knee, .78f) + shift, 7f, SportCoral)
    }
}

fun DrawScope.drawMachineMovement(pattern: MachineMovementPattern, contractionProgress: Float) {
    val t = contractionProgress.coerceIn(0f, 1f)
    val scale = min(size.width / 240f, size.height / 180f)
    withTransform({
        translate(center.x - 120f * scale, center.y - 90f * scale)
        scale(scale, scale, Offset.Zero)
    }) {
        link(Offset(12f, 167f), Offset(228f, 167f), 6f)
        when (pattern) {
            LAT_PULLDOWN_MACHINE, PEC_DECK_MACHINE -> frontStation(pattern, t)
            LEG_PRESS_45_MACHINE -> legPress(t)
            CABLE_TRICEPS_PUSHDOWN -> pushdown(t)
            HACK_SQUAT_MACHINE, SMITH_SQUAT -> guidedSquat(pattern, t)
            LYING_LEG_CURL_MACHINE -> proneCurl(t)
            CABLE_GLUTE_KICKBACK -> kickback(t)
            CABLE_CROSSOVER -> crossover(t)
            else -> seatedMachine(pattern, t)
        }
    }
}

private fun DrawScope.seatedMachine(pattern: MachineMovementPattern, t: Float) {
    val hip = Offset(91f, 112f)
    val knee = Offset(133f, 112f)
    val tilt = when (pattern) {
        AB_CRUNCH_MACHINE -> -.06f + .84f * t
        SEATED_ROW_MACHINE -> .18f - .24f * t
        PREACHER_CURL_MACHINE -> .14f
        else -> -.06f
    }
    val shoulder = hip + polar(51f, tilt - 1.571f)
    val head = shoulder + polar(21f, tilt - 1.48f)
    link(Offset(100f, 165f), Offset(100f, 122f), 8f)
    pad(Offset(82f, 123f), Offset(123f, 123f))
    if (pattern != SEATED_ROW_MACHINE && pattern != PREACHER_CURL_MACHINE) {
        link(Offset(79f, 123f), Offset(74f, 51f), 7f)
        pad(Offset(77f, 109f), Offset(74f, 55f))
    }
    val extension = pattern == LEG_EXTENSION_MACHINE
    val curl = pattern == SEATED_LEG_CURL_MACHINE
    val shin = when {
        extension -> 1.66f - 1.61f * t
        curl -> .05f + 1.85f * t
        else -> 1.45f
    }
    val ankle = knee + polar(46f, shin)
    val hand: Offset
    val elbow: Offset
    when (pattern) {
        LEG_EXTENSION_MACHINE, SEATED_LEG_CURL_MACHINE -> {
            val roller = knee + polar(39f, shin) + polar(9f, shin + if (curl) 1.571f else -1.571f)
            stack(38f, t, Offset(61f, 143f), knee)
            link(Offset(105f, 164f), knee, 7f)
            link(knee, roller, 6f, chrome)
            wheel(roller, 9f)
            hand = Offset(105f, 108f)
            elbow = joint(shoulder, hand, 26f, 1f)
            link(Offset(104f, 123f), hand, 5f, chrome)
            link(hand - Offset(7f, 0f), hand + Offset(7f, 0f), 6f)
        }
        SEATED_ROW_MACHINE -> {
            hand = Offset(152f - 42f * t, 80f + 6f * t)
            elbow = joint(shoulder, hand, 28f, 1f)
            stack(208f, t, Offset(186f, 89f), hand)
            link(Offset(186f, 90f), Offset(186f, 165f), 6f)
        }
        PREACHER_CURL_MACHINE -> {
            elbow = shoulder + Offset(20f, 20f)
            hand = elbow + polar(27f, .64f - 2.62f * t)
            stack(207f, t, Offset(185f, 135f), elbow)
            link(Offset(124f, 165f), elbow, 7f)
            pad(shoulder + Offset(-1f, 12f), elbow + Offset(5f, 18f), 13f)
            link(elbow + depth, hand + depth, 6f, chrome)
            wheel(elbow + depth)
        }
        AB_CRUNCH_MACHINE -> {
            hand = shoulder + polar(16f, tilt - .2f)
            elbow = shoulder + polar(23f, tilt + .92f)
            stack(38f, t, Offset(58f, 34f), shoulder)
            link(hip, shoulder, 7f)
            pad(shoulder - Offset(7f, 3f), hand, 12f)
            wheel(hip)
        }
        SHOULDER_PRESS_MACHINE -> {
            hand = Offset(107f - 10f * t, 52f - 43f * t)
            elbow = joint(shoulder, hand, 27f, 1f)
            val carriage = Offset(65f, hand.y)
            stack(34f, t, Offset(54f, 142f), carriage)
            link(Offset(65f, 8f), Offset(65f, 166f), 4f, chrome)
            link(carriage, hand, 6f)
            wheel(carriage)
        }
        else -> {
            val pivot = Offset(121f, 19f)
            hand = pivot + polar(54f, 1.88f - .67f * t)
            elbow = joint(shoulder, hand, 27f, 1f)
            stack(37f, t, pivot, hand)
            link(pivot, hand, 6f, chrome)
            wheel(pivot)
        }
    }
    limb(shoulder + depth, elbow + depth, hand + depth, color = far)
    legs(hip, knee, ankle, ankle + polar(15f, shin - 1.32f), when {
        extension -> -3f
        curl -> 3f
        else -> 0f
    })
    body(hip, shoulder, head, pattern)
    if (extension || curl) {
        wheel(knee, 6f)
        if (curl) pad(Offset(106f, 102f), Offset(124f, 102f), 9f)
    }
    link(hand - Offset(0f, 7f), hand + Offset(0f, 7f), 5f, chrome)
    limb(shoulder, elbow, hand)
    if (pattern == SHOULDER_PRESS_MACHINE) drawCircle(SportCoral, 6f, shoulder)
    if (pattern == PREACHER_CURL_MACHINE) {
        link(lerp(shoulder, elbow, .22f), lerp(shoulder, elbow, .8f), 7f, SportCoral)
    }
}

private fun DrawScope.guidedSquat(pattern: MachineMovementPattern, t: Float) {
    val hack = pattern == HACK_SQUAT_MACHINE
    val hip: Offset
    val shoulder: Offset
    val ankle: Offset
    if (hack) {
        hip = Offset(101f - 32f * t, 117f - 32f * t)
        shoulder = hip - Offset(34f, 34f)
        ankle = Offset(136f, 145f)
        link(Offset(12f, 62f), Offset(115f, 165f), 9f)
        link(Offset(15f, 59f), Offset(118f, 162f), 3f, chrome)
        link(Offset(125f, 166f), Offset(175f, 116f), 9f)
        val slide = Offset(-20f, 22f)
        link(shoulder + slide, hip + slide, 11f, chrome)
        link(hip + slide, hip, 7f)
        link(shoulder + slide, shoulder, 7f)
        pad(shoulder + Offset(-8f, 9f), hip + Offset(-8f, 9f), 12f)
        pad(shoulder - Offset(10f, 0f), shoulder - Offset(0f, 10f))
        wheel(hip + slide, 13f)
    } else {
        hip = Offset(88f + 26f * t, 117f - 36f * t)
        val dx = 119f - hip.x
        shoulder = Offset(119f, hip.y - sqrt(47f * 47f - dx * dx))
        ankle = Offset(125f, 159f)
        for (x in 72..168 step 96) {
            link(Offset(x.toFloat(), 12f), Offset(x.toFloat(), 165f), 8f)
            link(Offset(x.toFloat(), 12f), Offset(x.toFloat(), 165f), 3f, chrome)
            wheel(Offset(x.toFloat(), shoulder.y), 12f)
        }
        link(Offset(72f, 12f), Offset(168f, 12f), 7f)
        link(Offset(55f, shoulder.y), Offset(185f, shoulder.y), 5f, chrome)
    }
    val knee = joint(hip, ankle, if (hack) 45.5f else 40f, -1f)
    legs(hip, knee, ankle, ankle + if (hack) Offset(13f, -13f) else Offset(16f, 1f), -3f)
    body(hip, shoulder, shoulder + if (hack) Offset(-10f, -19f) else Offset(5f, -19f), pattern)
    val hand = shoulder + if (hack) Offset(7f, -7f) else Offset(16f, 0f)
    limb(shoulder, shoulder + Offset(-2f, 23f), hand)
}

private fun DrawScope.proneCurl(t: Float) {
    val hip = Offset(109f, 93f)
    val shoulder = Offset(61f, 105f)
    val knee = Offset(150f, 104f)
    val angle = .26f - 2.14f * t
    val ankle = knee + polar(43f, angle)
    val roller = knee + polar(38f, angle) + polar(10f, angle - 1.571f)
    stack(212f, t, Offset(190f, 147f), knee)
    link(Offset(66f, 165f), Offset(66f, 118f), 7f)
    link(Offset(147f, 165f), knee, 7f)
    pad(Offset(51f, 120f), Offset(109f, 106f))
    pad(Offset(109f, 106f), Offset(147f, 117f))
    link(knee, roller, 6f, chrome)
    wheel(roller, 9f)
    legs(hip, knee, ankle, ankle + polar(14f, angle + 1.34f), -3f)
    body(hip, shoulder, Offset(39f, 106f), LYING_LEG_CURL_MACHINE)
    wheel(knee)
    link(Offset(65f, 144f), Offset(32f, 140f), 5f, chrome)
    limb(shoulder, Offset(55f, 132f), Offset(35f, 140f))
}

private fun DrawScope.kickback(t: Float) {
    val hip = Offset(111f, 80f)
    val shoulder = Offset(151f, 49f)
    val knee = hip + polar(41f, 1.66f + .86f * t)
    val ankle = knee + polar(39f, 1.82f + .86f * t)
    stack(210f, t, Offset(186f, 151f), ankle)
    link(Offset(186f, 17f), Offset(186f, 165f), 7f)
    limb(hip, Offset(126f, 119f), Offset(115f, 159f), true, far)
    link(Offset(115f, 159f), Offset(132f, 160f), 8f, far)
    limb(hip, knee, ankle, true)
    link(ankle, ankle + polar(14f, .4f + .86f * t), 8f, near)
    pad(ankle - Offset(3f, 0f), ankle + Offset(3f, 0f), 11f)
    body(hip, shoulder, Offset(166f, 33f), CABLE_GLUTE_KICKBACK)
    limb(shoulder, Offset(164f, 72f), Offset(186f, 65f))
}

private fun DrawScope.crossover(t: Float) {
    val hip = Offset(120f, 89f)
    val chest = Offset(120f, 45f)
    body(hip, chest, Offset(120f, 24f), CABLE_CROSSOVER)
    link(Offset(104f, 45f), Offset(136f, 45f), 17f, near)
    for (side in -1..1 step 2) {
        val s = side.toFloat()
        val shoulder = chest + Offset(17f * s, 0f)
        val ankle = Offset(120f + 21f * s, 157f)
        limb(hip + Offset(6f * s, 0f), Offset(120f + 18f * s, 122f), ankle, true)
        link(ankle, ankle + Offset(s * 12f, 3f), 8f, near)
        link(chest + Offset(s * 5f, 6f), shoulder + Offset(-5f * s, 3f), 9f, SportCoral)
        // Front projection shortens the arms as the hands travel toward the viewer.
        val angle = 1.65f * t
        val hand = Offset(120f + s * 62f * cos(angle), 47f + 25f * sin(angle))
        val elbow = Offset(120f + s * (18f + 22f * cos(angle)), 55f + 10f * sin(angle))
        stack(120f + 98f * s, t, Offset(120f + 78f * s, 19f), hand)
        link(hand, hand + Offset(5f * s, -6f), 5f, chrome)
        limb(shoulder, elbow, hand, color = if (side == 1) near else far)
    }
}

// Front projection. Mirror both arms around the seat, with the elbows outside the grips.
private fun DrawScope.frontStation(pattern: MachineMovementPattern, t: Float) {
    val pull = pattern == LAT_PULLDOWN_MACHINE
    val hip = Offset(106f, 119f)
    val shoulder = hip.copy(y = 77f)
    val bar = hip.copy(y = 32f + 51f * t)
    stack(204f, t, Offset(106f, 19f), if (pull) bar else Offset(106f, 28f + t * 15f))
    link(hip, hip.copy(y = 165f), 8f)
    pad(Offset(83f, 126f), Offset(129f, 126f))
    if (!pull) {
        pad(hip, shoulder.copy(y = 66f), 30f)
        link(Offset(65f, 28f), Offset(147f, 28f), 6f)
        link(Offset(106f, 28f), Offset(106f, 28f + t * 15f), 7f, chrome)
    }
    body(hip, shoulder, shoulder.copy(y = 55f), pattern)
    link(Offset(91f, 78f), Offset(121f, 78f), 15f, near)
    for (side in listOf(-1f, 1f)) {
        val knee = hip + Offset(side * 18f, 5f)
        val ankle = knee.copy(y = 159f)
        limb(hip, knee, ankle, leg = true)
        link(ankle, ankle + Offset(side * 9f, 2f), 8f, near)
        val arm = shoulder + Offset(side * 15f, 0f)
        val grip = if (pull) bar + Offset(side * 52f, 4f) else {
            val pivot = Offset(106f + side * 41f, 28f)
            val horizontal = 29f - 62f * t
            val end = pivot + Offset(side * horizontal, sqrt((56f * 56f - horizontal * horizontal).coerceAtLeast(0f)))
            link(pivot, end, 6f)
            wheel(pivot)
            pad(end, end + Offset(0f, 14f), 7f)
            end
        }
        // The forearm projects toward the viewer as the handles close.
        val elbow = if (pull) joint(arm, grip, 31f, side) else {
            val reach = grip - arm
            val forward = 12f + 37f * t
            val distance = sqrt(reach.getDistanceSquared() + forward * forward)
            val drop = sqrt((31f * 31f - distance * distance / 4f).coerceAtLeast(0f))
            (arm + grip) * .5f + Offset(0f, drop)
        }
        limb(arm, elbow, grip)
        val target = if (pull) hip + Offset(side * 8f, -17f) else shoulder + Offset(side * 4f, 6f)
        link(target, arm + Offset(-side * 2f, 6f), 7f, SportCoral)
        if (pull) {
            val bend = bar + Offset(side * 40f, 0f)
            link(bar, bend, 3f, chrome)
            link(bend, grip + Offset(side * 7f, 2f), 4f, chrome)
        }
    }
    if (pull) pad(Offset(82f, 115f), Offset(130f, 115f), 8f)
}

private fun DrawScope.legPress(t: Float) {
    val hip = Offset(85f, 138f)
    val shoulder = Offset(51f, 101f)
    val ankle = hip + Offset(43f, -29f) + Offset(32f, -32f) * t
    val sled = ankle + Offset(9f, -10f)
    val across = Offset(1f, 1f)
    link(Offset(209f, 34f), Offset(209f, 166f), 8f)
    for (shift in listOf(0f, 9f)) {
        link(Offset(84f, 158f + shift), Offset(209f, 33f + shift), 4f, chrome)
    }
    pad(Offset(39f, 98f), Offset(83f, 149f), 13f)
    pad(Offset(83f, 149f), Offset(114f, 149f))
    link(Offset(68f, 132f), Offset(68f, 166f), 8f)
    link(sled - across * 25f, sled + across * 28f, 7f)
    val plate = sled + across * 17f
    drawCircle(seam, 16f, plate)
    wheel(plate, 12f)
    body(hip, shoulder, Offset(42f, 83f), LEG_PRESS_45_MACHINE)
    legs(hip, joint(hip, ankle, 49f, -1f), ankle, ankle - across * 14f, -4f)
    val grip = Offset(96f, 143f)
    limb(shoulder, joint(shoulder, grip, 32f, 1f), grip)
    wheel(grip, 4f)
}

private fun DrawScope.pushdown(t: Float) {
    val hip = Offset(96f, 101f)
    val shoulder = Offset(106f, 53f)
    val elbow = Offset(104f, 84f)
    val hand = elbow + polar(32f, -.48f + 1.95f * t)
    stack(189f, t, Offset(151f, 19f), hand)
    legs(hip, Offset(104f, 130f), Offset(92f, 159f), Offset(109f, 161f))
    body(hip, shoulder, Offset(111f, 34f), CABLE_TRICEPS_PUSHDOWN)
    limb(shoulder + depth, elbow + depth, hand + depth, color = far)
    limb(shoulder, elbow, hand)
    link(Offset(102f, 60f), Offset(101f, 77f), 6f, SportCoral)
    link(hand - depth, hand + depth, 4f, chrome)
}
