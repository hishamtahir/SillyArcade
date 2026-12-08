package com.sillyarcade.game4stop

import com.sillyarcade.R

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sillyarcade.core.architecture.GameEvent
import com.sillyarcade.core.architecture.Rating
import com.sillyarcade.core.architecture.color
import com.sillyarcade.core.architecture.label
import com.sillyarcade.core.juice.drawArcadeText
import com.sillyarcade.core.juice.AnimatedScale
import com.sillyarcade.core.juice.CountdownNumber
import com.sillyarcade.core.juice.FloatingScore
import com.sillyarcade.core.juice.JuiceAnimations
import com.sillyarcade.core.juice.ParticleBurst
import com.sillyarcade.core.juice.PulsingGlow
import com.sillyarcade.core.juice.ScreenShake
import com.sillyarcade.core.juice.SquashStretch
import com.sillyarcade.core.juice.rememberSpring
import com.sillyarcade.core.theme.ArcadeColors
import com.sillyarcade.core.theme.ArcadeShapes
import com.sillyarcade.core.theme.ArcadeTypography
import dagger.hilt.android.scopes.ViewModelScoped
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StopGameScreen(
    viewModel: StopViewModel = hiltViewModel(),
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val shakeIntensity = remember { mutableStateOf(0f) }
    val particleTrigger = remember { mutableStateOf(0) }
    val floatingScoreTrigger = remember { mutableStateOf(0) }
    val floatingScoreText = remember { mutableStateOf("") }
    val floatingScoreColor = remember { mutableStateOf(Color.White) }
    val density = LocalDensity.current

    LaunchedEffect(state) {
        if (state.phase == StopPhase.PLAYING) {
            val job = scope.launch {
                while (viewModel.state.value.phase == StopPhase.PLAYING) {
                    val dt = 1f / 60f
                    viewModel.onEvent(GameEvent.TimerTick((dt * 1000).toLong()))
                    delay(16)
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        ScreenShake(
            modifier = Modifier.fillMaxSize(),
            intensity = shakeIntensity.value
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TopBarStop(
                    score = state.score,
                    round = state.round,
                    maxRounds = state.maxRounds,
                    highScore = state.highScore,
                    onBack = onBack
                )

                when (state.phase) {
                    StopPhase.IDLE -> {
                        StartOverlayStop(onStart = { viewModel.onEvent(GameEvent.Start) }, scope = scope)
                    }
                    StopPhase.COUNTDOWN -> {
                        CountdownNumber(
                            number = state.countdown,
                            onFinish = {},
                            color = ArcadeColors.Game4Color
                        )
                    }
                    StopPhase.PLAYING -> {
                        MeterArea(
                            state = state,
                            scope = scope,
                            shakeIntensity = shakeIntensity,
                            particleTrigger = particleTrigger,
                            floatingScoreTrigger = floatingScoreTrigger,
                            floatingScoreText = floatingScoreText,
                            floatingScoreColor = floatingScoreColor,
                            onTap = { viewModel.onEvent(GameEvent.Tap(0f, 0f)) }
                        )
                    }
                    StopPhase.ROUND_RESULT -> {
                        RoundResultOverlay(
                            round = state.round,
                            roundScore = state.roundScores.lastOrNull() ?: 0,
                            rating = state.roundRatings.lastOrNull() ?: Rating.OK,
                            deviation = abs(state.meterValue - state.targetValue),
                            onContinue = {}
                        )
                    }
                    StopPhase.ROUND_END -> {
                        RoundEndScreenStop(
                            score = state.score,
                            rating = getOverallRating(state.score),
                            isNewHighScore = state.score > state.highScore,
                            highScore = state.highScore,
                            roundScores = state.roundScores,
                            roundRatings = state.roundRatings,
                            onRestart = { viewModel.onEvent(GameEvent.Restart) },
                            onBack = onBack,
                            scope = scope
                        )
                    }
                }
            }
        }

        FloatingScore(
            modifier = Modifier.align(Alignment.Center),
            text = floatingScoreText.value,
            color = floatingScoreColor.value,
            trigger = floatingScoreTrigger.value,
            scope = scope
        )

        ParticleBurst(
            modifier = Modifier.fillMaxSize(),
            trigger = particleTrigger.value,
            color = ArcadeColors.Game4Color,
            particleCount = 15,
            scope = scope
        )
    }
}

@Composable
fun TopBarStop(score: Int, round: Int, maxRounds: Int, highScore: Int, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            androidx.compose.material3.Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = "Back"
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ROUND $round / $maxRounds", style = ArcadeTypography.labelMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Text(score.toString(), style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.Game4Color))
        }

        Column(horizontalAlignment = Alignment.End) {
            Text("BEST", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Text(highScore.toString(), style = ArcadeTypography.titleLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun ColumnScope.MeterArea(
    state: StopState,
    scope: CoroutineScope,
    shakeIntensity: androidx.compose.runtime.MutableState<Float>,
    particleTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreText: androidx.compose.runtime.MutableState<String>,
    floatingScoreColor: androidx.compose.runtime.MutableState<Color>,
    onTap: () -> Unit
) {
    val meterWidth = 300f
    val meterHeight = 60f
    val targetX = state.targetValue * meterWidth

    val surfaceVariantColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(meterWidth.dp, meterHeight.dp)) {
            val width = meterWidth
            val height = meterHeight
            val centerY = height / 2
            val radius = height / 2 - 4

            // Background track
            drawRoundRect(
                color = surfaceVariantColor,
                topLeft = Offset(0f, 0f),
                size = androidx.compose.ui.geometry.Size(width, height),
                cornerRadius = CornerRadius(radius, radius)
            )

            // Hidden zone
            if (state.isHidden) {
                val hiddenLeft = state.hiddenZoneStart * width
                val hiddenRight = state.hiddenZoneEnd * width
                drawRect(
                    color = Color.Black.copy(alpha = 0.8f),
                    topLeft = Offset(hiddenLeft, 0f),
                    size = androidx.compose.ui.geometry.Size(hiddenRight - hiddenLeft, height)
                )
                // Question marks
                var x = hiddenLeft + 20
                while (x <= hiddenRight - 20) {
                    drawArcadeText(
                        text = "?",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 24.sp,
                        topLeft = Offset(x - 6, centerY - 12)
                    )
                    x += 40
                }
            }

            // Target marker
            val targetColor = ArcadeColors.Game4Color
            drawLine(
                color = targetColor,
                start = Offset(targetX, 0f),
                end = Offset(targetX, height),
                strokeWidth = 3f,
                pathEffect = androidx.compose.ui.graphics.PathEffect.Companion.dashPathEffect(floatArrayOf(8f, 4f), 0f)
            )
            // Target triangle
            val trianglePath = Path()
            trianglePath.moveTo(targetX, 0f)
            trianglePath.lineTo(targetX - 8, 16f)
            trianglePath.lineTo(targetX + 8, 16f)
            trianglePath.close()
            drawPath(trianglePath, color = targetColor, style = Fill)

            // Meter fill
            val fillWidth = state.meterValue * width
            val fillColor = when {
                state.meterValue < state.targetValue - 0.1f -> ArcadeColors.Game4Color.copy(alpha = 0.6f)
                state.meterValue > state.targetValue + 0.1f -> Color.Red.copy(alpha = 0.6f)
                else -> ArcadeColors.AccentLime.copy(alpha = 0.8f)
            }
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(2f, 2f),
                size = androidx.compose.ui.geometry.Size(max(0f, fillWidth - 4), height - 4),
                cornerRadius = CornerRadius(radius - 2, radius - 2)
            )

            // Moving needle
            val needleX = state.meterValue * width
            drawLine(
                color = Color.White,
                start = Offset(needleX, 0f),
                end = Offset(needleX, height),
                strokeWidth = 2f
            )
            drawCircle(
                color = Color.White,
                center = Offset(needleX, centerY),
                radius = 10f,
                style = Fill
            )
            drawCircle(
                color = fillColor,
                center = Offset(needleX, centerY),
                radius = 6f,
                style = Fill
            )
        }

        // Instruction
        Text(
            text = if (state.isHidden) "Target is HIDDEN! 🤫" else "Stop at the target ▼",
            style = ArcadeTypography.bodyMedium.copy(color = if (state.isHidden) Color.Red else androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        )

        // Big tap button
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp)
                .height(80.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onTap() })
                },
            shape = ArcadeShapes.pill,
            color = ArcadeColors.Game4Color,
            border = androidx.compose.foundation.BorderStroke(3.dp, Color.White.copy(alpha = 0.5f))
        ) {
            Text("STOP!", style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
fun RoundResultOverlay(
    round: Int,
    roundScore: Int,
    rating: Rating,
    deviation: Float,
    onContinue: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("ROUND $round", style = ArcadeTypography.titleLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text(rating.label(), style = ArcadeTypography.displayMedium.copy(color = rating.color()))
        Text("+$roundScore", style = ArcadeTypography.headlineLarge.copy(color = ArcadeColors.Game4Color))
        Text("Deviation: ${(deviation * 100).toInt()}%", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    }
}

@Composable
fun StartOverlayStop(onStart: () -> Unit, scope: CoroutineScope) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PulsingGlow(
            modifier = Modifier.size(100.dp),
            color = ArcadeColors.Game4Color,
            periodMs = 1500
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArcadeColors.Game4Color.copy(alpha = 0.2f), ArcadeShapes.full)
                    .clip(ArcadeShapes.full),
                contentAlignment = Alignment.Center
            ) {
                Text("🎯", fontSize = 48.sp)
            }
        }

        Text("STOP AT ZERO", style = ArcadeTypography.displaySmall.copy(color = ArcadeColors.Game4Color))
        Text("Stop the meter at the target", style = ArcadeTypography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text("Later rounds: target gets HIDDEN! 🤫", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        Text("5 rounds total - aim for PERFECT!", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp)
                .height(60.dp),
            shape = ArcadeShapes.pill,
            color = ArcadeColors.Game4Color,
            onClick = onStart
        ) {
            Text("TAP TO START", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
fun RoundEndScreenStop(
    score: Int,
    rating: Rating,
    isNewHighScore: Boolean,
    highScore: Int,
    roundScores: List<Int>,
    roundRatings: List<Rating>,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(rating.label(), style = ArcadeTypography.displayMedium.copy(color = rating.color()))
        Text("$score", style = ArcadeTypography.displayLarge.copy(color = ArcadeColors.Game4Color))

        // Round breakdown
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            roundScores.forEachIndexed { index, roundScore ->
                val roundRating = roundRatings[index]
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("R${index + 1}", style = ArcadeTypography.labelMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    Text(roundRating.label(), style = ArcadeTypography.labelMedium.copy(color = roundRating.color()))
                    Text("+$roundScore", style = ArcadeTypography.labelMedium.copy(color = ArcadeColors.Game4Color, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                }
            }
        }

        if (isNewHighScore) {
            Text("NEW HIGH SCORE! 🏆", style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.AccentLime))
        } else {
            Text("Best: $highScore", style = ArcadeTypography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = ArcadeShapes.pill,
                color = ArcadeColors.Game4Color,
                onClick = onRestart
            ) {
                Text("AGAIN", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = ArcadeShapes.pill,
                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                onClick = onBack
            ) {
                Text("MENU", style = ArcadeTypography.labelLarge.copy(color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

fun getOverallRating(score: Int): Rating = when {
    score >= 4000 -> Rating.PERFECT
    score >= 3000 -> Rating.GREAT
    score >= 2000 -> Rating.GOOD
    score >= 1000 -> Rating.OK
    score >= 400 -> Rating.POOR
    else -> Rating.DISASTER
}
