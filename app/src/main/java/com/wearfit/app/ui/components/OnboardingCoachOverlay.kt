package com.wearfit.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wearfit.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun OnboardingCoachOverlay(
    coachTabBounds: Rect?,
    onDismiss: () -> Unit,
    onOpenCoach: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler { if (step > 0) step-- else onDismiss() }
    val progress by animateFloatAsState(
        (step + 1) / 3f, spring(dampingRatio = 1f), label = "Progresso"
    )
    val target = coachTabBounds.takeIf { step == 0 }
    BoxWithConstraints(
        modifier.fillMaxSize().semantics { paneTitle = "Tutorial do Coach" },
        contentAlignment = if (target != null) Alignment.BottomCenter else Alignment.Center
    ) {
        Spotlight(target)
        val bottom = if (target == null) 16.dp else {
            maxHeight - with(LocalDensity.current) { target.top.toDp() } + 36.dp
        }
        val insets = if (target == null) WindowInsets.safeDrawing else {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
        }
        Surface(
            modifier = Modifier.windowInsetsPadding(insets)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottom)
                .widthIn(max = 440.dp).fillMaxWidth(),
            color = GraphiteSurface,
            contentColor = IvoryPrimary,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, GraphiteOutline)
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = SportCoral,
                    trackColor = GraphiteOutline
                )
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("COACH   ·   ${step + 1} / 3", color = SecondarySteel, style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = onDismiss) { Text("Pular", color = SecondarySteel) }
                }
                AnimatedContent(targetState = step, label = "Etapa") { page ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            when (page) {
                                0 -> "Monte sua carteira aqui"
                                1 -> "Escolha sua inspiração"
                                else -> "Revise cada dia"
                            },
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            when (page) {
                                0 -> "Na aba Coach, organize seus treinos de 3 a 6 dias por semana."
                                1 -> "Escolha entre 100 atletas e influenciadores ou diga seu objetivo. O Coach compara a proposta com sua rotina."
                                else -> "Confira os exercícios em máquinas e polias e aplique a semana toda com um toque."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        when (page) {
                            1 -> PromptPreview()
                            2 -> WeekPreview()
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (step > 0) TextButton(onClick = { step-- }) { Text("Voltar", color = IvoryPrimary) }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { if (step == 2) onOpenCoach() else step++ },
                        colors = ButtonDefaults.buttonColors(containerColor = SportCoral, contentColor = GraphiteBg),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(if (step == 2) "Ir para o Coach" else "Próximo") }
                }
            }
        }
    }
}

@Composable
private fun Spotlight(target: Rect?) {
    val pulse = if (target != null) {
        rememberInfiniteTransition(label = "Destaque").animateFloat(
            initialValue = 0.55f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
            label = "Anel"
        )
    } else null
    Canvas(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        drawRect(Color.Black.copy(alpha = 0.76f))
        if (target != null) {
            val radius = CornerRadius(20.dp.toPx())
            drawRoundRect(Color.Transparent, target.topLeft, target.size, radius, blendMode = BlendMode.Clear)
            val intensity = pulse?.value ?: 1f
            drawRoundRect(
                SportCoral.copy(alpha = intensity), target.topLeft, target.size, radius,
                style = Stroke((1f + intensity).dp.toPx())
            )
            val tip = Offset(target.center.x, target.top - 6.dp.toPx())
            drawLine(SportCoral, tip - Offset(0f, 30.dp.toPx()), tip, 2.dp.toPx())
            for (side in listOf(-1, 1)) {
                drawLine(SportCoral, tip, tip + Offset(side * 5.dp.toPx(), -6.dp.toPx()), 2.dp.toPx())
            }
        }
    }
}

private val examples = listOf("Cristiano Ronaldo", "Gracyanne", "Ramon Dino")

@Composable
private fun PromptPreview() {
    var typed by remember { mutableStateOf("") }
    var visibleChips by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        repeat(examples.size) {
            delay(180)
            visibleChips++
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            for (name in examples) {
                val prompt = "Quero treinar como $name"
                for (length in 1..prompt.length) {
                    typed = prompt.take(length)
                    delay(48)
                }
                delay(1900)
            }
        }
    }
    Column(Modifier.clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "$typed│",
            modifier = Modifier.fillMaxWidth().background(GraphiteBg, RoundedCornerShape(14.dp)).padding(14.dp),
            minLines = 2,
            style = MaterialTheme.typography.bodyMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            examples.forEachIndexed { index, name ->
                AnimatedVisibility(visibleChips > index, enter = fadeIn() + slideInVertically { it / 3 }) {
                    Text(
                        name.substringBefore(' '),
                        Modifier.background(GraphiteElevated, RoundedCornerShape(50)).padding(8.dp),
                        color = SecondarySteel, style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

private val exercises = listOf(
    "Supino na máquina", "Remada na polia", "Cadeira extensora",
    "Elevação lateral na polia", "Tríceps na polia"
)

@Composable
private fun WeekPreview() {
    var day by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1600)
            day = (day + 1) % exercises.size
        }
    }
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { }
            .background(GraphiteBg, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            exercises.indices.forEach { index ->
                val color by animateColorAsState(if (index == day) SportCoral else SecondarySteel, label = "Dia")
                Text("Dia ${index + 1}", color = color, style = MaterialTheme.typography.labelMedium)
            }
        }
        AnimatedContent(targetState = day, label = "Exercício") {
            Text(exercises[it], style = MaterialTheme.typography.titleMedium)
        }
        Surface(shape = RoundedCornerShape(10.dp), color = SportCoralContainer) {
            Text(
                "Aplicar carteira", Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                color = SportCoral, style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
