package com.sillyarcade.game1panic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.launchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavController
import com.sillyarcade.core.architecture.GameEvent
import com.sillyarcade.core.architecture.Rating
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
import dagger.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PanicGameScreen(
    viewModel: PanicViewModel = hiltViewModel(),
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val shakeIntensity = remember { mutableStateOf(0f) }
    val particleTrigger = remember { mutableStateOf(0) }
    val floatingScoreTrigger = remember { mutableStateOf(0) }
    val floatingScoreText = remember { mutableStateOf("") }
    val floatingScoreColor = remember { mutableStateOf(Color.White) }

    launchedEffect(state) {
        if (state.phase == com.sillyarcade.game1panic.PanicPhase.PLAYING) {
            val job = scope.launch {
                while (viewModel.state.value.phase == com.sillyarcade.game1panic.PanicPhase.PLAYING) {
                    val elapsed = System.currentTimeMillis() - (System.currentTimeMillis() - viewModel.state.value.timeRemainingMs)
                    viewModel.onEvent(GameEvent.TimerTick(elapsed))
                    delay(16)
                }
            }
        }
    }

    Box(
        modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        ScreenShake(
            modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
            intensity = shakeIntensity.value
        ) {
            Column(
                modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TopBar(
                    score = state.score,
                    timeRemainingMs = state.timeRemainingMs,
                    highScore = state.highScore,
                    onBack = onBack
                )

                when (state.phase) {
                    com.sillyarcade.game1panic.PanicPhase.IDLE -> {
                        StartPrompt(onStart = { viewModel.onEvent(GameEvent.Start) }, scope = scope)
                    }
                    com.sillyarcade.game1panic.PanicPhase.COUNTDOWN -> {
                        CountdownNumber(
                            number = state.countdown,
                            onFinish = {},
                            color = ArcadeColors.Game1Color
                        )
                    }
                    com.sillyarcade.game1panic.PanicPhase.PLAYING -> {
                        PanicButtonArea(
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
                    com.sillyarcade.game1panic.PanicPhase.ROUND_END -> {
                        RoundEndScreen(
                            score = state.score,
                            rating = Rating.values().first { it.label() == getRatingLabel(state.score) },
                            isNewHighScore = state.score > state.highScore,
                            highScore = state.highScore,
                            onRestart = { viewModel.onEvent(GameEvent.Restart) },
                            onBack = onBack,
                            scope = scope
                        )
                    }
                }
            }
        }

        FloatingScore(
            modifier = androidx.compose.foundation.layout.Modifier.align(Alignment.Center),
            text = floatingScoreText.value,
            color = floatingScoreColor.value,
            trigger = floatingScoreTrigger.value,
            scope = scope
        )

        ParticleBurst(
            modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
            trigger = particleTrigger.value,
            color = ArcadeColors.Game1Color,
            particleCount = 15,
            scope = scope
        )
    }
}

@Composable
fun TopBar(
    score: Int,
    timeRemainingMs: Long,
    highScore: Int,
    onBack: () -> Unit
) {
    Row(
        modifier = androidx.compose.foundation.layout.Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            androidx.compose.material3.Icon(
                painter = androidx.compose.ui.res.painterResource("ic_arrow_back"),
                contentDescription = "Back"
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SCORE", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Text(score.toString(), style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.Game1Color))
        }

        Column(horizontalAlignment = Alignment.End) {
            Text("BEST", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Text(highScore.toString(), style = ArcadeTypography.titleLarge.copy(color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface))
        }
    }
}

@Composable
fun StartPrompt(onStart: () -> Unit, scope: CoroutineScope) {
    val pulse = remember { mutableStateOf(0f) }
    launchedEffect(Unit) {
        while (true) {
            delay(800)
            pulse.value = 1f
            delay(200)
            pulse.value = 0f
        }
    }
    val animatedPulse by animateFloatAsState(targetValue = pulse.value, animationSpec = tween(200))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PulsingGlow(
            modifier = androidx.compose.foundation.layout.Modifier.size(120.dp),
            color = ArcadeColors.Game1Color,
            periodMs = 1500
        ) {
            Box(
                modifier = androidx.compose.foundation.layout.Modifier
                    .fillMaxSize()
                    .background(ArcadeColors.Game1Color.copy(alpha = 0.2f), ArcadeShapes.full)
                    .clip(ArcadeShapes.full),
                contentAlignment = Alignment.Center
            ) {
                Text("🎯", fontSize = 64.sp)
            }
        }

        Text("PANIC BUTTON", style = ArcadeTypography.displaySmall.copy(color = ArcadeColors.Game1Color))
        Text("Tap ONLY when the button glows", style = ArcadeTypography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text("Avoid fakeouts! ⚠️", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))

        AnimatedScale(
            scale = 1f + animatedPulse * 0.1f,
            spec = JuiceAnimations.Snappy
        ) {
            Surface(
                modifier = androidx.compose.foundation.layout.Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
                    .height(60.dp),
                shape = ArcadeShapes.pill,
                color = ArcadeColors.Game1Color,
                onClick = onStart
            ) {
                Text("TAP TO START", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.TextAlign.Center)
            }
        }
    }
}

@Composable
fun PanicButtonArea(
    state: PanicState,
    scope: CoroutineScope,
    shakeIntensity: androidx.compose.runtime.MutableState<Float>,
    particleTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreText: androidx.compose.runtime.MutableState<String>,
    floatingScoreColor: androidx.compose.runtime.MutableState<Color>,
    onTap: () -> Unit
) {
    val buttonScale by animateFloatAsState(
        targetValue = when (state.buttonState) {
            PanicViewModel.ButtonState.ARMED -> 1.15f
            PanicViewModel.ButtonState.FAKEOUT -> 0.9f
            PanicViewModel.ButtonState.COOLDOWN -> 0.95f
            else -> 1f
        },
        animationSpec = JuiceAnimations.Snappy
    )

    val buttonRotation by animateFloatAsState(
        targetValue = if (state.buttonState == PanicViewModel.ButtonState.FAKEOUT) 5f * (System.currentTimeMillis() % 200 / 100f - 1f) else 0f,
        animationSpec = tween(50)
    )

    val glowAlpha by animateFloatAsState(
        targetValue = when (state.buttonState) {
            PanicViewModel.ButtonState.ARMED -> 1f
            PanicViewModel.ButtonState.FAKEOUT -> 0.5f
            else -> 0f
        },
        animationSpec = tween(100)
    )

    val progress = if (state.targetWindow != null) {
        val now = System.currentTimeMillis()
        val window = state.targetWindow!!
        if (now >= window.startMs && now <= window.endMs) {
            1f - (now - window.startMs).toFloat() / (window.endMs - window.startMs)
        } else 0f
    } else 0f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = when (state.buttonState) {
                PanicViewModel.ButtonState.ARMED -> "TAP NOW! ✨"
                PanicViewModel.ButtonState.FAKEOUT -> "FAKEOUT! ⚠️"
                PanicViewModel.ButtonState.COOLDOWN -> "Wait for it..."
                else -> "Watch the button..."
            },
            style = ArcadeTypography.headlineSmall.copy(color = when (state.buttonState) {
                PanicViewModel.ButtonState.ARMED -> ArcadeColors.Game1Color
                PanicViewModel.ButtonState.FAKEOUT -> Color.Red
                else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            })
        )

        Box(
            modifier = androidx.compose.foundation.layout.Modifier.size(200.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer glow
            Box(
                modifier = androidx.compose.foundation.layout.Modifier
                    .size(220.dp)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                        rotationZ = buttonRotation
                    }
                    .drawBehind {
                        if (glowAlpha > 0) {
                            val color = if (state.fakeoutActive) Color.Red else ArcadeColors.Game1Color
                            drawCircle(
                                color = color.copy(alpha = glowAlpha * 0.4f),
                                radius = 110f,
                                style = Fill
                            )
                        }
                    }
            ) {}

            // Main button
            Surface(
                modifier = androidx.compose.foundation.layout.Modifier
                    .size(180.dp)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                        rotationZ = buttonRotation
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = onTap)
                    },
                shape = ArcadeShapes.full,
                color = when (state.buttonState) {
                    PanicViewModel.ButtonState.ARMED -> ArcadeColors.Game1Color
                    PanicViewModel.ButtonState.FAKEOUT -> Color.Red.copy(alpha = 0.8f)
                    PanicViewModel.ButtonState.COOLDOWN -> androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
                    else -> androidx.compose.material3.MaterialTheme.colorScheme.surface
                },
                border = androidx.compose.ui.graphics.BorderStroke(
                    4.dp,
                    when (state.buttonState) {
                        PanicViewModel.ButtonState.ARMED -> ArcadeColors.Game1Color
                        PanicViewModel.ButtonState.FAKEOUT -> Color.Red
                        else -> androidx.compose.material3.MaterialTheme.colorScheme.outline
                    }
                )
            ) {
                Box(
                    modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (state.buttonState) {
                            PanicViewModel.ButtonState.ARMED -> "💥"
                            PanicViewModel.ButtonState.FAKEOUT -> "💀"
                            PanicViewModel.ButtonState.COOLDOWN -> "⏳"
                            else -> "👁️"
                        },
                        fontSize = 64.sp
                    )
                }
            }

            // Progress ring
            if (state.targetWindow != null && state.buttonState != PanicViewModel.ButtonState.COOLDOWN) {
                Canvas(
                    modifier = androidx.compose.foundation.layout.Modifier
                        .size(240.dp)
                        .graphicsLayer {
                            scaleX = buttonScale
                            scaleY = buttonScale
                        }
                ) {
                    val sweepAngle = 360f * progress
                    drawArc(
                        color = if (state.fakeoutActive) Color.Red.copy(alpha = 0.8f) else ArcadeColors.Game1Color,
                        startAngle = 90f,
                        sweepAngle = -sweepAngle,
                        useCenter = false,
                        style = Stroke(width = 8f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                        size = androidx.compose.ui.geometry.Size(240f, 240f)
                    )
                }
            }
        }

        // Time remaining
        Text(
            text = "Time: ${(state.timeRemainingMs / 1000).toString().padStart(2, '0')}.${((state.timeRemainingMs % 1000) / 10).toString().padStart(2, '0')}",
            style = ArcadeTypography.titleMedium.copy(color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        )
    }
}

@Composable
fun RoundEndScreen(
    score: Int,
    rating: Rating,
    isNewHighScore: Boolean,
    highScore: Int,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope
) {
    val showContent = remember { mutableStateOf(false) }
    launchedEffect(Unit) {
        delay(300)
        showContent.value = true
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedScale(
            scale = if (showContent.value) 1f else 0.5f,
            spec = JuiceAnimations.Snappy
        ) {
            Text(rating.label(), style = ArcadeTypography.displayMedium.copy(color = rating.color()))
        }

        AnimatedScale(
            scale = if (showContent.value) 1f else 0.5f,
            spec = JuiceAnimations.Snappy
        ) {
            Text("${score}", style = ArcadeTypography.displayLarge.copy(color = ArcadeColors.Game1Color))
        }

        if (isNewHighScore) {
            Text("NEW HIGH SCORE! 🏆", style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.AccentLime))
        } else {
            Text("Best: $highScore", style = ArcadeTypography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }

        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.foundation.layout.height(24.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = androidx.compose.foundation.layout.Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = ArcadeShapes.pill,
                color = ArcadeColors.Game1Color,
                onClick = onRestart
            ) {
                Text("AGAIN", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.TextAlign.Center)
            }

            Surface(
                modifier = androidx.compose.foundation.layout.Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = ArcadeShapes.pill,
                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                onClick = onBack
            ) {
                Text("MENU", style = ArcadeTypography.labelLarge.copy(color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface), textAlign = androidx.compose.ui.text.TextAlign.Center)
            }
        }
    }
}

fun getRatingLabel(score: Int): String = when {
    score >= 5000 -> Rating.PERFECT.label()
    score >= 3500 -> Rating.GREAT.label()
    score >= 2000 -> Rating.GOOD.label()
    score >= 1000 -> Rating.OK.label()
    score >= 500 -> Rating.POOR.label()
    else -> Rating.DISASTER.label()
}