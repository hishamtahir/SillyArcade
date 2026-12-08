package com.sillyarcade.core.juice

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect.Companion.cornerPathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sillyarcade.core.theme.ArcadeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.Random

object JuiceAnimations {
    val FastSpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
    val MediumSpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
    val SlowSpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
    val Snappy = spring<Float>(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessHigh)
    val Wobble = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow)
    val CountdownPop = spring<Float>(dampingRatio = 0.6f, stiffness = 2000f)
    val SquashStretch = spring<Float>(dampingRatio = 0.5f, stiffness = 1500f)
    val ScreenShake = spring<Float>(dampingRatio = 0.8f, stiffness = 500f)
    val ParticleBurst = spring<Float>(dampingRatio = 1f, stiffness = 200f)
    val CardHover = spring<Float>(dampingRatio = 0.7f, stiffness = 300f)
}

@Composable
fun rememberSpring(
    target: Float,
    spec: AnimationSpec<Float> = JuiceAnimations.MediumSpring,
    label: String = ""
): androidx.compose.animation.core.Animatable<Float, AnimationVector1D> {
    val animatable = remember { androidx.compose.animation.core.Animatable(target) }
    androidx.compose.runtime.LaunchedEffect(target) {
        animatable.animateTo(target, animationSpec = spec)
    }
    return animatable
}

@Composable
fun AnimatedScale(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    spec: AnimationSpec<Float> = JuiceAnimations.Snappy,
    content: @Composable () -> Unit
) {
    val animatedScale by animateFloatAsState(targetValue = scale, animationSpec = spec, label = "AnimatedScale")
    Box(
        modifier = modifier.graphicsLayer { scaleX = animatedScale; scaleY = animatedScale },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun AnimatedRotation(
    modifier: Modifier = Modifier,
    degrees: Float = 0f,
    spec: AnimationSpec<Float> = JuiceAnimations.MediumSpring,
    content: @Composable () -> Unit
) {
    val animatedRotation by animateFloatAsState(targetValue = degrees, animationSpec = spec, label = "AnimatedRotation")
    Box(
        modifier = modifier.graphicsLayer { rotationZ = animatedRotation },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun SquashStretch(
    modifier: Modifier = Modifier,
    intensity: Float = 0f,
    spec: AnimationSpec<Float> = JuiceAnimations.SquashStretch,
    content: @Composable () -> Unit
) {
    val animatedIntensity by animateFloatAsState(targetValue = intensity, animationSpec = spec, label = "SquashStretch")
    val squash = 1f - animatedIntensity * 0.3f
    val stretch = 1f + animatedIntensity * 0.3f
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = if (animatedIntensity > 0) squash else stretch
                scaleY = if (animatedIntensity > 0) stretch else squash
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun ScreenShake(
    modifier: Modifier = Modifier,
    intensity: Float = 0f,
    spec: AnimationSpec<Float> = JuiceAnimations.ScreenShake,
    content: @Composable () -> Unit
) {
    val animatedIntensity by animateFloatAsState(targetValue = intensity, animationSpec = spec, label = "ScreenShake")
    val density = LocalDensity.current
    val shakePx = animatedIntensity * 12f
    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = (Math.sin(System.currentTimeMillis() / 16.0) * shakePx).toFloat()
                translationY = (Math.cos(System.currentTimeMillis() / 16.0) * shakePx * 0.5).toFloat()
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun ParticleBurst(
    modifier: Modifier = Modifier,
    trigger: Int,
    color: Color = ArcadeColors.AccentPink,
    particleCount: Int = 12,
    scope: CoroutineScope
) {
    val particles = remember { mutableStateOf<List<Particle>>(emptyList()) }
    val random = remember { Random() }

    androidx.compose.runtime.LaunchedEffect(trigger) {
        val newParticles = (1..particleCount).map { _ ->
            val angle = random.nextFloat() * 2 * Math.PI
            val speed = random.nextFloat() * 300 + 200
            val size = random.nextFloat() * 8 + 4
            val life = random.nextFloat() * 800 + 400
            Particle(
                x = 0f, y = 0f,
                vx = (Math.cos(angle) * speed).toFloat(),
                vy = (Math.sin(angle) * speed).toFloat(),
                size = size,
                color = color.copy(alpha = 0.9f),
                lifeMs = life.toLong(),
                maxLifeMs = life.toLong()
            )
        }
        particles.value = newParticles

        val job = scope.launch {
            while (particles.value.isNotEmpty()) {
                delay(16)
                particles.value = particles.value.map { it.update(16) }.filter { it.lifeMs > 0 }
            }
        }
        job.invokeOnCompletion { particles.value = emptyList() }
    }

    Box(
        modifier = modifier
            .drawWithCache {
                onDrawBehind {
                    particles.value.forEach { p ->
                        val alpha = (p.lifeMs.toFloat() / p.maxLifeMs).coerceIn(0f, 1f)
                        drawCircle(
                            color = p.color.copy(alpha = alpha * 0.9f),
                            center = Offset(p.x, p.y),
                            radius = p.size * alpha
                        )
                    }
                }
            }
    ) {}
}

data class Particle(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    var lifeMs: Long,
    val maxLifeMs: Long
) {
    fun update(dt: Long): Particle {
        x += vx * dt / 1000f
        y += vy * dt / 1000f
        lifeMs -= dt
        return this
    }
}

@Composable
fun FloatingScore(
    modifier: Modifier = Modifier,
    text: String,
    color: Color = Color.White,
    trigger: Int,
    scope: CoroutineScope
) {
    val offsetY = remember { mutableStateOf(0f) }
    val alpha = remember { mutableStateOf(1f) }
    val scale = remember { mutableStateOf(1f) }

    androidx.compose.runtime.LaunchedEffect(trigger) {
        offsetY.value = 0f
        alpha.value = 1f
        scale.value = 1f
        val job = scope.launch {
            val startTime = System.currentTimeMillis()
            while (System.currentTimeMillis() - startTime < 800) {
                delay(16)
                val progress = (System.currentTimeMillis() - startTime) / 800f
                offsetY.value = -60f * progress
                alpha.value = (1f - progress).coerceIn(0f, 1f)
                scale.value = 1f + progress * 0.5f
            }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = offsetY.value
                this.alpha = alpha.value
                scaleX = scale.value
                scaleY = scale.value
            }
    ) {
        Text(text, color = color.copy(alpha = alpha.value), fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
    }
}

@Composable
fun PulsingGlow(
    modifier: Modifier = Modifier,
    color: Color = ArcadeColors.AccentPink,
    periodMs: Int = 1500,
    content: @Composable () -> Unit
) {
    val progress = remember { mutableStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            delay(16)
            val time = System.currentTimeMillis() % periodMs
            progress.value = (time / periodMs.toFloat()) * 2f
            if (progress.value > 1f) progress.value = 2f - progress.value
        }
    }
    val glowRadius = 20f + progress.value * 30f
    Box(
        modifier = modifier
            .drawBehind {
                drawCircle(
                    color = color.copy(alpha = 0.3f * progress.value),
                    radius = glowRadius,
                    style = Fill
                )
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun CountdownNumber(
    modifier: Modifier = Modifier,
    number: Int,
    onFinish: () -> Unit,
    color: Color = Color.White
) {
    val scale by animateFloatAsState(targetValue = 1f, animationSpec = JuiceAnimations.CountdownPop, label = "CountdownNumber")
    val alpha by animateFloatAsState(targetValue = 1f, animationSpec = tween(200), label = "CountdownAlpha")

    androidx.compose.runtime.LaunchedEffect(number) {
        if (number <= 0) {
            delay(300)
            onFinish()
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (number > 0) number.toString() else "GO!",
            fontSize = 96.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            color = color,
            letterSpacing = -4.sp
        )
    }
}
fun DrawScope.drawArcadeText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    topLeft: Offset
) {
    val paint = android.graphics.Paint().apply {
        this.color = color.toArgb()
        textSize = fontSize.toPx()
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(text, topLeft.x, topLeft.y + fontSize.toPx(), paint)
}
