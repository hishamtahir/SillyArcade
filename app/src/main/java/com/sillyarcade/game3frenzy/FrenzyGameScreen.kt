package com.sillyarcade.game3frenzy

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.sqrt

@Composable
fun FrenzyGameScreen(
    viewModel: FrenzyViewModel = hiltViewModel(),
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

    launchedEffect(state, density) {
        if (state.phase == FrenzyPhase.IDLE && state.screenWidth == 0f) {
            val width = density.run { androidx.compose.ui.unit.IntSize(density.width, density.height) }.width
            val height = density.run { androidx.compose.ui.unit.IntSize(density.width, density.height) }.height
            // Screen size will be set by the canvas
        }
    }

    launchedEffect(state) {
        if (state.phase == FrenzyPhase.PLAYING) {
            val job = scope.launch {
                while (viewModel.state.value.phase == FrenzyPhase.PLAYING) {
                    val elapsed = System.currentTimeMillis()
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
            FrenzyGameCanvas(
                state = state,
                onBack = onBack,
                scope = scope,
                shakeIntensity = shakeIntensity,
                particleTrigger = particleTrigger,
                floatingScoreTrigger = floatingScoreTrigger,
                floatingScoreText = floatingScoreText,
                floatingScoreColor = floatingScoreColor
            )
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
            color = ArcadeColors.Game3Color,
            particleCount = 12,
            scope = scope
        )
    }
}

@Composable
fun FrenzyGameCanvas(
    state: FrenzyState,
    onBack: () -> Unit,
    scope: CoroutineScope,
    shakeIntensity: androidx.compose.runtime.MutableState<Float>,
    particleTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreText: androidx.compose.runtime.MutableState<String>,
    floatingScoreColor: androidx.compose.runtime.MutableState<Color>
) {
    Box(
        modifier = androidx.compose.foundation.layout.Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { x, y ->
                    viewModel.onEvent(GameEvent.Tap(x, y))
                })
            }
    ) {
        Canvas(modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize()) {
            drawRect(color = androidx.compose.material3.MaterialTheme.colorScheme.background)
        }

        when (state.phase) {
            FrenzyPhase.IDLE -> {
                StartOverlayFrenzy(onStart = { viewModel.onEvent(GameEvent.Start) }, scope = scope)
            }
            FrenzyPhase.COUNTDOWN -> {
                CountdownNumber(
                    number = state.countdown,
                    onFinish = {},
                    color = ArcadeColors.Game3Color
                )
            }
            FrenzyPhase.PLAYING -> {
                Column(
                    modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TopBarFrenzy(
                        score = state.score,
                        timeRemainingMs = state.timeRemainingMs,
                        combo = state.combo,
                        highScore = state.highScore,
                        onBack = onBack
                    )

                    Box(
                        modifier = androidx.compose.foundation.layout.Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Canvas(modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize()) {
                            for (target in state.targets) {
                                if (target.isActive) {
                                    drawTarget(target)
                                }
                            }
                        }
                    }

                    BottomInfoFrenzy(combo = state.combo, maxCombo = state.maxCombo)
                }
            }
            FrenzyPhase.ROUND_END -> {
                RoundEndScreenFrenzy(
                    score = state.score,
                    rating = getRating(state.score, state.tapsHit.toFloat() / max(1, state.tapsTotal)),
                    isNewHighScore = state.score > state.highScore,
                    highScore = state.highScore,
                    accuracy = if (state.tapsTotal > 0) state.tapsHit.toFloat() / state.tapsTotal else 0f,
                    onRestart = { viewModel.onEvent(GameEvent.Restart) },
                    onBack = onBack,
                    scope = scope
                )
            }
        }
    }
}

@Composable
fun TopBarFrenzy(score: Int, timeRemainingMs: Long, combo: Int, highScore: Int, onBack: () -> Unit) {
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
            Text(score.toString(), style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.Game3Color))
        }

        Column(horizontalAlignment = Alignment.End) {
            if (combo > 1) {
                Text("COMBO x$combo", style = ArcadeTypography.labelMedium.copy(color = ArcadeColors.AccentLime))
            }
            Text("BEST $highScore", style = ArcadeTypography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun BottomInfoFrenzy(combo: Int, maxCombo: Int) {
    Text("Max Combo: $maxCombo", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    Text("Tap targets fast! Avoid red decoys! ⚡", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
}

@Composable
fun Canvas(content: @Composable () -> Unit) {
    androidx.compose.foundation.Canvas(modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(), onDraw = {
        content()
    })
}

fun DrawScope.drawTarget(target: FrenzyTarget) {
    val color = Color(target.color)
    val age = System.currentTimeMillis() - target.spawnTime
    val lifeRatio = (age.toFloat() / target.maxLife).coerceIn(0f, 1f)
    val pulseScale = 1f + 0.1f * sin(age / 100f)

    val effectiveRadius = target.radius * pulseScale

    when (target.targetType) {
        FrenzyViewModel.TargetType.NORMAL -> {
            drawCircle(color = color, center = Offset(target.x, target.y), radius = effectiveRadius, style = Fill)
            drawCircle(color = Color.White.copy(alpha = 0.3f), center = Offset(target.x, target.y), radius = effectiveRadius * 0.6f, style = Fill)
            drawCircle(color = color.copy(alpha = 0.8f), center = Offset(target.x, target.y), radius = effectiveRadius, style = Stroke(width = 3f))
        }
        FrenzyViewModel.TargetType.BONUS -> {
            drawCircle(color = color, center = Offset(target.x, target.y), radius = effectiveRadius, style = Fill)
            drawStar(target.x, target.y, effectiveRadius, color = Color.White)
            drawCircle(color = Color.White.copy(alpha = 0.5f), center = Offset(target.x, target.y), radius = effectiveRadius, style = Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.Companion.dashPathEffect(floatArrayOf(10f, 5f), 0f)))
        }
        FrenzyViewModel.TargetType.PENALTY -> {
            drawCircle(color = color, center = Offset(target.x, target.y), radius = effectiveRadius, style = Fill)
            drawX(target.x, target.y, effectiveRadius * 0.7f, Color.White)
            drawCircle(color = Color.White.copy(alpha = 0.5f), center = Offset(target.x, target.y), radius = effectiveRadius, style = Stroke(width = 3f))
        }
        FrenzyViewModel.TargetType.DECOY -> {
            // Looks like normal but has subtle warning
            drawCircle(color = color, center = Offset(target.x, target.y), radius = effectiveRadius, style = Fill)
            drawCircle(color = Color.White.copy(alpha = 0.2f), center = Offset(target.x, target.y), radius = effectiveRadius * 0.6f, style = Fill)
            drawCircle(color = Color.Red.copy(alpha = 0.3f + 0.3f * sin(age / 200f)), center = Offset(target.x, target.y), radius = effectiveRadius, style = Stroke(width = 2f))
        }
        FrenzyViewModel.TargetType.SPLIT -> {
            drawCircle(color = color, center = Offset(target.x, target.y), radius = effectiveRadius, style = Fill)
            drawSplitIcon(target.x, target.y, effectiveRadius * 0.6f, Color.White)
            drawCircle(color = Color.White.copy(alpha = 0.5f), center = Offset(target.x, target.y), radius = effectiveRadius, style = Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.Companion.dashPathEffect(floatArrayOf(8f, 4f), 0f)))
        }
    }

    // Life indicator ring
    if (lifeRatio > 0.5f) {
        drawArc(
            color = Color.White.copy(alpha = 0.5f * (1f - lifeRatio)),
            startAngle = 90f,
            sweepAngle = -360f * lifeRatio,
            useCenter = false,
            style = Stroke(width = 2f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            size = androidx.compose.ui.geometry.Size(effectiveRadius * 2 + 8, effectiveRadius * 2 + 8),
            topLeft = Offset(target.x - effectiveRadius - 4, target.y - effectiveRadius - 4)
        )
    }
}

fun DrawScope.drawStar(cx: Float, cy: Float, radius: Float, color: Color) {
    val path = Path()
    val points = 5
    for (i in 0 until points * 2) {
        val angle = (i * PI / points) - PI / 2
        val r = if (i % 2 == 0) radius else radius * 0.4f
        val x = cx + cos(angle) * r
        val y = cy + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color, style = Fill)
}

fun DrawScope.drawX(cx: Float, cy: Float, size: Float, color: Color) {
    val half = size
    drawLine(color, Offset(cx - half, cy - half), Offset(cx + half, cy + half), strokeWidth = 4f)
    drawLine(color, Offset(cx + half, cy - half), Offset(cx - half, cy + half), strokeWidth = 4f)
}

fun DrawScope.drawSplitIcon(cx: Float, cy: Float, radius: Float, color: Color) {
    // Two circles side by side
    drawCircle(color, Offset(cx - radius * 0.5f, cy), radius * 0.5f, Fill)
    drawCircle(color, Offset(cx + radius * 0.5f, cy), radius * 0.5f, Fill)
}

@Composable
fun StartOverlayFrenzy(onStart: () -> Unit, scope: CoroutineScope) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PulsingGlow(
            modifier = androidx.compose.foundation.layout.Modifier.size(100.dp),
            color = ArcadeColors.Game3Color,
            periodMs = 1500
        ) {
            Box(
                modifier = androidx.compose.foundation.layout.Modifier
                    .fillMaxSize()
                    .background(ArcadeColors.Game3Color.copy(alpha = 0.2f), ArcadeShapes.full)
                    .clip(ArcadeShapes.full),
                contentAlignment = Alignment.Center
            ) {
                Text("⚡", fontSize = 48.sp)
            }
        }

        Text("TAP FRENZY", style = ArcadeTypography.displaySmall.copy(color = ArcadeColors.Game3Color))
        Text("Tap targets before they vanish!", style = ArcadeTypography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text("Green = Bonus  |  Red = Penalty  |  Purple = Split", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        Text("Watch for sneaky decoys! 👀", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))

        Surface(
            modifier = androidx.compose.foundation.layout.Modifier
                .fillMaxWidth()
                .padding(32.dp)
                .height(60.dp),
            shape = ArcadeShapes.pill,
            color = ArcadeColors.Game3Color,
            onClick = onStart
        ) {
            Text("TAP TO START", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.TextAlign.Center)
        }
    }
}

@Composable
fun RoundEndScreenFrenzy(
    score: Int,
    rating: Rating,
    isNewHighScore: Boolean,
    highScore: Int,
    accuracy: Float,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(rating.label(), style = ArcadeTypography.displayMedium.copy(color = rating.color()))
        Text("$score", style = ArcadeTypography.displayLarge.copy(color = ArcadeColors.Game3Color))
        Text("Accuracy: ${(accuracy * 100).toInt()}%", style = ArcadeTypography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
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
                color = ArcadeColors.Game3Color,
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

fun getRating(score: Int, accuracy: Float): Rating = when {
    score >= 15000 && accuracy > 0.8 -> Rating.PERFECT
    score >= 10000 && accuracy > 0.7 -> Rating.GREAT
    score >= 5000 && accuracy > 0.6 -> Rating.GOOD
    score >= 2000 -> Rating.OK
    score >= 500 -> Rating.POOR
    else -> Rating.DISASTER
}