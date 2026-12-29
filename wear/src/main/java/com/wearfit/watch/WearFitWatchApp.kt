package com.wearfit.watch

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.wearfit.protocol.Action
import com.wearfit.protocol.WatchWorkoutState

@Composable
fun WearFitWatchApp(ui: WatchUiState, ambient: Boolean, send: (Action) -> Unit) {
    WearTheme {
        AppScaffold {
            key(ui.workout.setId, ui.seconds > 0, ui.workout.isActive) {
                WorkoutScreen(ui, ambient, send)
            }
        }
    }
}

@Composable
private fun WorkoutScreen(ui: WatchUiState, ambient: Boolean, send: (Action) -> Unit) {
    val workout = ui.workout
    val hasSet = workout.isActive && workout.setNumber > 0
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val capture = LocalScrollCaptureInProgress.current
    ScreenScaffold(
        scrollState = state,
        scrollIndicator = { if (!capture && !ambient) ScrollIndicator(state) },
        edgeButton = {
            if (hasSet && !ambient && ui.seconds == 0L) {
                EdgeButton(
                    onClick = { send(Action.COMPLETE_SET) },
                    modifier = Modifier.scrollable(
                        state, Orientation.Vertical, reverseDirection = true,
                        overscrollEffect = rememberOverscrollEffect()
                    )
                ) { Text("Concluir série") }
            }
        }
    ) { padding ->
        TransformingLazyColumn(
            state = state,
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                    transformation = SurfaceTransformation(spec)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            when {
                                !workout.isActive -> "WearFit"
                                hasSet -> "Série ${workout.setNumber} de ${workout.totalSets}"
                                else -> workout.planName
                            },
                            style = type.labelMedium, color = colors.primary, textAlign = TextAlign.Center
                        )
                        Text(
                            when {
                                !workout.isActive -> "Inicie um treino no celular"
                                hasSet -> workout.exerciseName
                                workout.totalWorkoutSets == 0 -> "Adicione exercícios no celular"
                                else -> "Finalize o treino no celular"
                            },
                            style = type.titleMedium, color = colors.onBackground, textAlign = TextAlign.Center
                        )
                        if (hasSet && ui.seconds == 0L) {
                            val weight = workout.weightKg.toString().removeSuffix(".0").replace('.', ',')
                            Text("$weight kg × ${workout.reps}", style = type.titleSmall, color = colors.onBackground)
                        }
                        if (ui.disconnected) Text("Celular desconectado", style = type.bodySmall)
                    }
                }
            }
            if (ui.seconds > 0 && !ambient) {
                item {
                    Card(
                        onClick = { send(Action.ADD_REST_30S) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(spec)
                    ) {
                        Text("Descanso  %d:%02d".format(ui.seconds / 60, ui.seconds % 60), style = type.titleSmall)
                        Text("+30s", color = colors.primary)
                    }
                }
                item {
                    Button(
                        onClick = { send(Action.SKIP_REST) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(spec)
                    ) { Text("Pular", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
                }
            }
            if (!ambient && ui.bpm != null) {
                item {
                    ListHeader(
                        modifier = Modifier.transformedHeight(this, spec).clip(CircleShape)
                            .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                        backgroundColor = colors.surfaceContainer,
                        transformation = SurfaceTransformation(spec)
                    ) { Text("♥  ${ui.bpm} bpm", color = colors.primary, style = type.labelMedium) }
                }
            }
            if (hasSet && !ambient && ui.seconds == 0L) {
                item {
                    ButtonGroup(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                            .minimumVerticalContentPadding(ButtonGroupDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(spec),
                        contentPadding = PaddingValues()
                    ) {
                        for ((label, action) in listOf("−2,5" to Action.ADJUST_WEIGHT_MINUS, "+2,5" to Action.ADJUST_WEIGHT_PLUS)) {
                            val source = remember { MutableInteractionSource() }
                            FilledTonalButton(
                                onClick = { send(action) },
                                interactionSource = source,
                                modifier = Modifier.animateWidth(source).weight(1f)
                            ) { Text(label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
                        }
                    }
                }
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun ActivePreview() {
    WearFitWatchApp(WatchUiState(WatchWorkoutState(true, "Peito", "Supino reto", 2, 4, 32.5, 10), bpm = 123), false) {}
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun IdlePreview() {
    WearFitWatchApp(WatchUiState(bpm = 72), false) {}
}
