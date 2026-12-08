package com.sillyarcade.game2stack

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
import androidx.compose.ui.geometry.Size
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
import kotlin.math.abs

@Composable
fun StackGameScreen(
    viewModel: StackViewModel = hiltViewModel(),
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
        if (state.phase == StackPhase.IDLE && state.screenWidth == 0f) {
            val width = density.run { androidx.compose.ui.unit.IntSize(density.width, density.height) }.width
            val height = density.run { androidx.compose.ui.unit.IntSize(density.width, density.height) }.height
            viewModel.onEvent(GameEvent.Start)
            // We'll set screen size via a custom event
        }
    }

    launchedEffect(state) {
        if (state.phase == StackPhase.PLAYING) {
            val job = scope.launch {
                while (viewModel.state.value.phase == StackPhase.PLAYING) {
                    val dt = 1f / 60f
                    viewModel.onEvent(GameEvent.PhysicsStep(dt))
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
            StackGameCanvas(
                state = state,
                onTap = { viewModel.onEvent(GameEvent.Tap(0f, 0f)) },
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
            color = ArcadeColors.Game2Color,
            particleCount = 20,
            scope = scope
        )
    }
}

@Composable
fun StackGameCanvas(
    state: StackState,
    onTap: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope,
    shakeIntensity: androidx.compose.runtime.MutableState<Float>,
    particleTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreText: androidx.compose.runtime.MutableState<String>,
    floatingScoreColor: androidx.compose.runtime.MutableState<Color>
) {
    val screenWidth = state.screenWidth
    val screenHeight = state.screenHeight

    Box(
        modifier = androidx.compose.foundation.layout.Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = onTap)
            }
    ) {
        // Background
        Canvas(modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize()) {
            drawRect(color = androidx.compose.material3.MaterialTheme.colorScheme.background)
        }

        when (state.phase) {
            StackPhase.IDLE -> {
                StartOverlay(onStart = { viewModel.onEvent(GameEvent.Start) }, scope = scope)
            }
            StackPhase.PLAYING, StackPhase.COLLAPSING -> {
                Column(
                    modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TopBarStack(score = state.score, highScore = state.highScore, combo = state.combo, onBack = onBack)
                    GameArea(
                        state = state,
                        shakeIntensity = shakeIntensity,
                        particleTrigger = particleTrigger,
                        floatingScoreTrigger = floatingScoreTrigger,
                        floatingScoreText = floatingScoreText,
                        floatingScoreColor = floatingScoreColor,
                        scope = scope
                    )
                    BottomInfo(perfectStacks = state.perfectStacks)
                }
            }
            StackPhase.ROUND_END -> {
                RoundEndScreenStack(
                    score = state.score,
                    rating = getRating(state.score),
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

@Composable
fun TopBarStack(score: Int, highScore: Int, combo: Int, onBack: () -> Unit) {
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
            Text("HEIGHT", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Text("${score}", style = ArcadeTypography.headlineMedium.copy(color = ArcadeColors.Game2Color))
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
fun GameArea(
    state: StackState,
    shakeIntensity: androidx.compose.runtime.MutableState<Float>,
    particleTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreTrigger: androidx.compose.runtime.MutableState<Int>,
    floatingScoreText: androidx.compose.runtime.MutableState<String>,
    floatingScoreColor: androidx.compose.runtime.MutableState<Color>,
    scope: CoroutineScope
) {
    Box(
        modifier = androidx.compose.foundation.layout.Modifier
            .fillMaxWidth()
            .weight(1f)
    ) {
        Canvas(
            modifier = androidx.compose.foundation.layout.Modifier.fillMaxSize()
        ) {
            val baseX = state.baseX
            val baseY = state.baseY
            val baseWidth = state.baseWidth
            val baseHeight = state.baseHeight
            val baseRotation = state.baseRotation

            // Draw placed blocks
            for (block in state.blocks) {
                if (block.isPlaced) {
                    val color = Color(block.color)
                    drawBlock(
                        x = block.x,
                        y = block.y,
                        width = block.width,
                        height = block.height,
                        rotation = block.rotation + baseRotation,
                        color = color,
                        isPerfect = false
                    )
                }
            }

            // Draw base
            drawBlock(
                x = baseX,
                y = baseY,
                width = baseWidth,
                height = baseHeight,
                rotation = baseRotation,
                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                isPerfect = false
            )

            // Draw current falling block
            state.currentBlock?.let { block ->
                val color = Color(block.color)
                drawBlock(
                    x = block.x,
                    y = block.y,
                    width = block.width,
                    height = block.height,
                    rotation = block.rotation,
                    color = color.copy(alpha = 0.9f),
                    isPerfect = false
                )

                // Ghost preview
                val supportY = findSupportYForPreview(state.blocks, block.x, block.width, baseY, baseHeight, baseWidth)
                drawBlock(
                    x = block.x,
                    y = supportY - block.height / 2,
                    width = block.width,
                    height = block.height,
                    rotation = 0f,
                    color = color.copy(alpha = 0.3f),
                    isPerfect = false
                )
            }
        }
    }
}

fun findSupportYForPreview(blocks: List<StackBlock>, x: Float, width: Float, baseY: Float, baseHeight: Float, baseWidth: Float): Float {
    var highestY = baseY - baseHeight / 2
    for (block in blocks) {
        if (block.isPlaced) {
            val blockLeft = block.x - block.width / 2
            val blockRight = block.x + block.width / 2
            val checkLeft = x - width / 2
            val checkRight = x + width / 2
            if (checkRight > blockLeft && checkLeft < blockRight) {
                val topY = block.y - block.height / 2
                if (topY < highestY) highestY = topY
            }
        }
    }
    return highestY
}

fun DrawScope.drawBlock(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    rotation: Float,
    color: Color,
    isPerfect: Boolean
) {
    val halfW = width / 2
    val halfH = height / 2
    val cosR = cos(rotation)
    val sinR = sin(rotation)

    val points = arrayOf(
        Offset(-halfW, -halfH),
        Offset(halfW, -halfH),
        Offset(halfW, halfH),
        Offset(-halfW, halfH)
    ).map { p ->
        Offset(
            x + p.x * cosR - p.y * sinR,
            y + p.x * sinR + p.y * cosR
        )
    }

    val path = Path()
    path.moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
        path.lineTo(points[i].x, points[i].y)
    }
    path.close()

    drawPath(path, color = color, style = Fill)
    drawPath(path, color = color.copy(alpha = 0.5f), style = Stroke(width = 2f))

    // Highlight top edge
    val topLeft = points[0]
    val topRight = points[1]
    drawLine(
        color = Color.White.copy(alpha = 0.3f),
        start = topLeft,
        end = topRight,
        strokeWidth = 2f
    )
}

@Composable
fun BottomInfo(perfectStacks: Int) {
    Text("Perfect: $perfectStacks", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    Text("Tap to nudge • Balance carefully!", style = ArcadeTypography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
}

@Composable
fun StartOverlay(onStart: () -> Unit, scope: CoroutineScope) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PulsingGlow(
            modifier = androidx.compose.foundation.layout.Modifier.size(100.dp),
            color = ArcadeColors.Game2Color,
            periodMs = 1500
        ) {
            Box(
                modifier = androidx.compose.foundation.layout.Modifier
                    .fillMaxSize()
                    .background(ArcadeColors.Game2Color.copy(alpha = 0.2f), ArcadeShapes.full)
                    .clip(ArcadeShapes.full),
                contentAlignment = Alignment.Center
            ) {
                Text("🏗️", fontSize = 48.sp)
            }
        }

        Text("WOBBLY STACK", style = ArcadeTypography.displaySmall.copy(color = ArcadeColors.Game2Color))
        Text("Stack blocks on the wobbling base", style = ArcadeTypography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text("Tap to nudge falling blocks toward center", style = ArcadeTypography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))

        Surface(
            modifier = androidx.compose.foundation.layout.Modifier
                .fillMaxWidth()
                .padding(32.dp)
                .height(60.dp),
            shape = ArcadeShapes.pill,
            color = ArcadeColors.Game2Color,
            onClick = onStart
        ) {
            Text("TAP TO START", style = ArcadeTypography.labelLarge.copy(color = ArcadeColors.OnPrimary), textAlign = androidx.compose.ui.text.TextAlign.Center)
        }
    }
}

@Composable
fun RoundEndScreenStack(
    score: Int,
    rating: Rating,
    isNewHighScore: Boolean,
    highScore: Int,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(rating.label(), style = ArcadeTypography.displayMedium.copy(color = rating.color()))
        Text("$score", style = ArcadeTypography.displayLarge.copy(color = ArcadeColors.Game2Color))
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
                color = ArcadeColors.Game2Color,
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

fun getRating(score: Int): Rating = when {
    score >= 5000 -> Rating.PERFECT
    score >= 3000 -> Rating.GREAT
    score >= 1500 -> Rating.GOOD
    score >= 500 -> Rating.OK
    score >= 100 -> Rating.POOR
    else -> Rating.DISASTER
}