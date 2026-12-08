package com.sillyarcade.game5fakeout

import com.sillyarcade.R

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun FakeoutGameScreen(
    viewModel: FakeoutViewModel = hiltViewModel(),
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
        if (state.phase == FakeoutPhase.PLAYING) {
            val job = scope.launch {
                while (viewModel.state.value.phase == FakeoutPhase.PLAYING) {
                    val elapsed = System.currentTimeMillis()
                    viewModel.onEvent(GameEvent.TimerTick(elapsed))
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
                TopBarFakeout(
                    score = state.score,
                    streak = state.streak,
                    timeRemainingMs = state.timeRemainingMs,
                    highScore = state.highScore,
                    currentRule = state.currentRule,
                    ruleFlipActive = state.ruleFlipActive,
                    onBack = onBack
                )

                when (state.phase) {
                    FakeoutPhase.IDLE -> {
                        StartOverlayFakeout(onStart = { viewModel.onEvent(GameEvent.Start) }, scope = scope)
                    }
                    FakeoutPhase.COUNTDOWN -> {
                        CountdownNumber(
                            number = state.countdown,
                            onFinish = {},
                            color = ArcadeColors.Game5Color
                        )
                    }
                    FakeoutPhase.PLAYING -> {
                        CueArea(
                            state = state,
                            scope = scope,
                            shakeIntensity = shakeIntensity,
                            particleTrigger = particleTrigger,
                            floatingScoreTrigger = floatingScoreTrigger,
                            floatingScoreText = floatingScoreText,
                            floatingScoreColor = floatingScoreColor,
                            onTap = { x, y -> viewModel.onEvent(GameEvent.Tap(x, y)) },
                            onHold = { viewModel.onEvent(GameEvent.LongPress(0f, 0f)) }
                        )
                    }
                    FakeoutPhase.ROUND_END -> {
                        RoundEndScreenFakeout(
                            score = state.score,
                            rating = getRating(state.score, state.correctResponses.toFloat() / max(1, state.totalResponses)),
                            isNewHighScore = state.score > state.highScore,
                            highScore = state.highScore,
                            accuracy = if (state.totalResponses > 0) state.correctResponses.toFloat() / state.totalResponses else 0f,
                            maxStreak = state.maxStreak,
                            fakeoutsCaught = state.fakeoutsCaught,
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
            color = ArcadeColors.Game5Color,
            particleCount = 15,
            scope = scope
        )
    }
}

@Composable
fun TopBarFakeout(
    score: Int,
    streak: Int,
    timeRemainingMs: Long,
    highScore: Int,
    currentRule: Rule,
    ruleFlipActive: Boolean,
    onBack: () -> Unit
) {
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
            Text("SCORE", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Text(score.toString(), style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.Game5Color))
            if (streak > 0) {
                Text("STREAK x$streak", style = ArcadeTypography.labelMedium.copy(color = ArcadeColors.AccentLime))
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            if (ruleFlipActive) {
                Text("RULE: ${currentRule.name}", style = ArcadeTypography.labelSmall.copy(color = Color.Red))
            }
            Text("BEST $highScore", style = ArcadeTypography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun ColumnScope.CueArea(
    state: FakeoutState,
    scope: CoroutineScope,
    shakeIntensity: androidx.compose.runtime.MutableState<Float>,
    particleTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreText: androidx.compose.runtime.MutableState<String>,
    floatingScoreColor: androidx.compose.runtime.MutableState<Color>,
    onTap: (Float, Float) -> Unit,
    onHold: () -> Unit
) {
    val cueScale by animateFloatAsState(
        targetValue = if (state.currentCue != null) 1f else 0f,
        animationSpec = JuiceAnimations.Snappy
    )
    val cueRotation by animateFloatAsState(
        targetValue = if (state.currentCue?.cueType == CueType.FLIP) (System.currentTimeMillis() % 1000 / 500f - 1f) * 10f else 0f,
        animationSpec = tween(50)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        // Current cue
        AnimatedScale(
            scale = cueScale,
            spec = JuiceAnimations.Snappy
        ) {
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .graphicsLayer { rotationZ = cueRotation }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset -> onTap(offset.x, offset.y) },
                            onLongPress = { onHold() }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    state.currentCue?.let { cue ->
                        drawCue(cue, size.width / 2, size.height / 2, size.width * 0.4f, state.currentRule)
                    }
                }

                // Response window indicator
                state.currentCue?.let { cue ->
                    val elapsed = System.currentTimeMillis() - (System.currentTimeMillis() - state.timeRemainingMs)
                    val progress = 1f - (elapsed.toFloat() / cue.responseWindow).coerceIn(0f, 1f)
                    if (progress > 0) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = ArcadeColors.Game5Color.copy(alpha = 0.5f),
                                startAngle = 90f,
                                sweepAngle = -360f * progress,
                                useCenter = false,
                                style = Stroke(width = 8f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                size = androidx.compose.ui.geometry.Size(size.width, size.height)
                            )
                        }
                    }
                }
            }
        }

        // Next cue preview
        state.nextCue?.let { nextCue ->
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .padding(top = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCue(nextCue, size.width / 2, size.height / 2, size.width * 0.35f, Rule.NORMAL)
                }
            }
        }
    }

    // Action hint
    state.currentCue?.let { cue ->
        val requiredAction = getRequiredActionForDisplay(cue, state.currentRule)
        Text(
            text = getActionText(requiredAction),
            style = ArcadeTypography.titleLarge.copy(color = if (cue.isFakeout) Color.Red else ArcadeColors.Game5Color)
        )
    }

    // Rule indicator
    if (state.ruleFlipActive) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .height(40.dp),
            shape = ArcadeShapes.pill,
            color = Color.Red.copy(alpha = 0.2f),
            border = androidx.compose.foundation.BorderStroke(2.dp, Color.Red)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚠️ RULE FLIP: ", style = ArcadeTypography.labelMedium.copy(color = Color.Red))
                Text(state.currentRule.name, style = ArcadeTypography.labelMedium.copy(color = Color.Red, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                Text(" ACTIVE!", style = ArcadeTypography.labelMedium.copy(color = Color.Red))
            }
        }
    }
}

fun DrawScope.drawCue(
    cue: FakeoutCue,
    cx: Float,
    cy: Float,
    radius: Float,
    rule: Rule
) {
    val color = Color(cue.color)
    val isFakeout = cue.isFakeout

    when (cue.cueType) {
        CueType.ARROW -> {
            drawArrow(cx, cy, radius, cue.direction, color, isFakeout)
        }
        CueType.COLOR -> {
            drawCircle(color = color, center = Offset(cx, cy), radius = radius, style = Fill)
            if (isFakeout) {
                drawCircle(color = Color.Red.copy(alpha = 0.3f), center = Offset(cx, cy), radius = radius, style = Fill)
            }
        }
        CueType.TEXT -> {
            val text = getDirectionText(cue.direction)
            drawArcadeText(
                text = text,
                color = Color.White,
                fontSize = 32.sp,
                topLeft = Offset(cx - text.length * 8f, cy - 16f)
            )
            drawCircle(color = color.copy(alpha = 0.2f), center = Offset(cx, cy), radius = radius, style = Fill)
        }
        CueType.SHAPE -> {
            drawShape(cx, cy, radius, cue.direction, color, isFakeout)
        }
        CueType.FLIP -> {
            drawFlipIcon(cx, cy, radius, color)
        }
    }

    // Fakeout warning
    if (isFakeout && cue.cueType != CueType.FLIP) {
        drawCircle(color = Color.Red.copy(alpha = 0.15f + 0.15f * sin(System.currentTimeMillis() / 200f).toFloat()), center = Offset(cx, cy), radius = radius * 1.2f, style = Fill)
    }
}

fun DrawScope.drawArrow(cx: Float, cy: Float, radius: Float, direction: Direction, color: Color, isFakeout: Boolean) {
    val angle = when (direction) {
        Direction.UP -> -PI / 2
        Direction.DOWN -> PI / 2
        Direction.LEFT -> PI
        Direction.RIGHT -> 0.0
        else -> -PI / 2
    }.toFloat()

    val path = Path()
    val tipX = cx + cos(angle) * radius
    val tipY = cy + sin(angle) * radius
    val baseAngle = angle + PI.toFloat()
    val baseX1 = cx + cos(baseAngle + 0.5f) * radius * 0.5f
    val baseY1 = cy + sin(baseAngle + 0.5f) * radius * 0.5f
    val baseX2 = cx + cos(baseAngle - 0.5f) * radius * 0.5f
    val baseY2 = cy + sin(baseAngle - 0.5f) * radius * 0.5f

    path.moveTo(tipX, tipY)
    path.lineTo(baseX1, baseY1)
    path.lineTo(baseX2, baseY2)
    path.close()

    drawPath(path, color = color, style = Fill)
    drawPath(path, color = Color.White.copy(alpha = 0.3f), style = Stroke(width = 2f))

    if (isFakeout) {
        // Cross out
        drawLine(Color.Red, Offset(cx - radius, cy - radius), Offset(cx + radius, cy + radius), strokeWidth = 4f)
        drawLine(Color.Red, Offset(cx + radius, cy - radius), Offset(cx - radius, cy + radius), strokeWidth = 4f)
    }
}

fun DrawScope.drawShape(cx: Float, cy: Float, radius: Float, direction: Direction, color: Color, isFakeout: Boolean) {
    val sides = when (direction) {
        Direction.UP -> 3
        Direction.DOWN -> 4
        Direction.LEFT -> 5
        Direction.RIGHT -> 6
        else -> 3
    }

    val path = Path()
    for (i in 0 until sides) {
        val angle = ((i * 2 * PI / sides) - PI / 2).toFloat()
        val x = cx + cos(angle) * radius
        val y = cy + sin(angle) * radius
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()

    drawPath(path, color = color, style = Fill)
    drawPath(path, color = Color.White.copy(alpha = 0.3f), style = Stroke(width = 2f))

    if (isFakeout) {
        drawCircle(color = Color.Red.copy(alpha = 0.3f), center = Offset(cx, cy), radius = radius * 0.8f, style = Fill)
    }
}

fun DrawScope.drawFlipIcon(cx: Float, cy: Float, radius: Float, color: Color) {
    // Two arrows in a circle
    val path1 = Path()
    val path2 = Path()

    path1.moveTo(cx, cy - radius * 0.6f)
    path1.lineTo(cx - radius * 0.3f, cy - radius * 0.2f)
    path1.lineTo(cx + radius * 0.3f, cy - radius * 0.2f)
    path1.close()

    path2.moveTo(cx, cy + radius * 0.6f)
    path2.lineTo(cx - radius * 0.3f, cy + radius * 0.2f)
    path2.lineTo(cx + radius * 0.3f, cy + radius * 0.2f)
    path2.close()

    drawPath(path1, color = color, style = Fill)
    drawPath(path2, color = color, style = Fill)
    drawCircle(color = color.copy(alpha = 0.2f), center = Offset(cx, cy), radius = radius, style = Fill)
}

fun getRequiredActionForDisplay(cue: FakeoutCue, rule: Rule): Direction {
    var action = cue.direction

    when (rule) {
        Rule.NORMAL -> action
        Rule.REVERSED -> {
            action = when (action) {
                Direction.UP -> Direction.DOWN
                Direction.DOWN -> Direction.UP
                Direction.LEFT -> Direction.RIGHT
                Direction.RIGHT -> Direction.LEFT
                Direction.TAP -> Direction.HOLD
                Direction.HOLD -> Direction.TAP
                else -> action
            }
        }
        Rule.SWAPPED -> {
            action = when (action) {
                Direction.UP -> Direction.LEFT
                Direction.LEFT -> Direction.UP
                Direction.DOWN -> Direction.RIGHT
                Direction.RIGHT -> Direction.DOWN
                else -> action
            }
        }
        Rule.INVERTED -> {
            action = when (action) {
                Direction.TAP -> Direction.HOLD
                Direction.HOLD -> Direction.TAP
                else -> action
            }
        }
    }

    return action
}

fun getActionText(direction: Direction): String = when (direction) {
    Direction.UP -> "SWIPE UP ↑"
    Direction.DOWN -> "SWIPE DOWN ↓"
    Direction.LEFT -> "SWIPE LEFT ←"
    Direction.RIGHT -> "SWIPE RIGHT →"
    Direction.TAP -> "TAP! 👆"
    Direction.HOLD -> "HOLD! 🤚"
}

fun getDirectionText(direction: Direction): String = when (direction) {
    Direction.UP -> "UP"
    Direction.DOWN -> "DOWN"
    Direction.LEFT -> "LEFT"
    Direction.RIGHT -> "RIGHT"
    Direction.TAP -> "TAP"
    Direction.HOLD -> "HOLD"
}

@Composable
fun StartOverlayFakeout(onStart: () -> Unit, scope: CoroutineScope) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PulsingGlow(
            modifier = Modifier.size(100.dp),
            color = ArcadeColors.Game5Color,
            periodMs = 1500
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArcadeColors.Game5Color.copy(alpha = 0.2f), ArcadeShapes.full)
                    .clip(ArcadeShapes.full),
                contentAlignment = Alignment.Center
            ) {
                Text("🎭", fontSize = 48.sp)
            }
        }

        Text("FAKEOUT REFLEX", style = ArcadeTypography.displaySmall.copy(color = ArcadeColors.Game5Color))
        Text("Follow the cues... but don't get tricked!", style = ArcadeTypography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text("Red cues = FAKEOUT (do nothing!)", style = ArcadeTypography.bodyMedium, color = Color.Red)
        Text("Rules can FLIP: Reverse, Swap, Invert", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        Text("Tap / Hold / Swipe as directed", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp)
                .height(60.dp),
            shape = ArcadeShapes.pill,
            color = ArcadeColors.Game5Color,
            onClick = onStart
        ) {
            Text("TAP TO START", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
fun RoundEndScreenFakeout(
    score: Int,
    rating: Rating,
    isNewHighScore: Boolean,
    highScore: Int,
    accuracy: Float,
    maxStreak: Int,
    fakeoutsCaught: Int,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(rating.label(), style = ArcadeTypography.displayMedium.copy(color = rating.color()))
        Text("$score", style = ArcadeTypography.displayLarge.copy(color = ArcadeColors.Game5Color))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Accuracy: ${(accuracy * 100).toInt()}%", style = ArcadeTypography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Text("Max Streak: $maxStreak", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Text("Fakeouts Caught: $fakeoutsCaught", style = ArcadeTypography.bodyMedium.copy(color = ArcadeColors.AccentLime))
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
                color = ArcadeColors.Game5Color,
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

fun getRating(score: Int, accuracy: Float): Rating = when {
    score >= 10000 && accuracy > 0.85 -> Rating.PERFECT
    score >= 6000 && accuracy > 0.75 -> Rating.GREAT
    score >= 3000 && accuracy > 0.65 -> Rating.GOOD
    score >= 1000 -> Rating.OK
    score >= 300 -> Rating.POOR
    else -> Rating.DISASTER
}
