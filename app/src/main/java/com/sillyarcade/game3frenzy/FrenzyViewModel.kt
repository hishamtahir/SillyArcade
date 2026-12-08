package com.sillyarcade.game3frenzy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sillyarcade.core.architecture.BaseViewModel
import com.sillyarcade.core.architecture.GameEvent
import com.sillyarcade.core.architecture.GameState
import com.sillyarcade.core.architecture.Rating
import com.sillyarcade.core.audio.SoundId
import com.sillyarcade.core.audio.SoundManager
import com.sillyarcade.core.haptics.HapticPattern
import com.sillyarcade.core.haptics.HapticsManager
import com.sillyarcade.core.persistence.GameStatsRepository
import com.sillyarcade.core.theme.ArcadeColors
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.min
import kotlin.math.max

data class FrenzyTarget(
    val id: Int,
    val x: Float,
    val y: Float,
    val radius: Float,
    val vx: Float,
    val vy: Float,
    val color: Int,
    val targetType: TargetType,
    val spawnTime: Long,
    val maxLife: Long,
    var isActive: Boolean = true
) {
    fun copy(
        x: Float = this.x,
        y: Float = this.y,
        vx: Float = this.vx,
        vy: Float = this.vy,
        isActive: Boolean = this.isActive
    ) = FrenzyTarget(id, x, y, radius, vx, vy, color, targetType, spawnTime, maxLife, isActive)
}

enum class TargetType {
    NORMAL, BONUS, PENALTY, DECOY, SPLIT
}

data class FrenzyState(
    val phase: FrenzyPhase = FrenzyPhase.IDLE,
    val targets: List<FrenzyTarget> = emptyList(),
    val score: Int = 0,
    val timeRemainingMs: Long = 20000,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val tapsTotal: Int = 0,
    val tapsHit: Int = 0,
    val highScore: Int = 0,
    val playCount: Int = 0,
    val countdown: Int = 3,
    val screenWidth: Float = 0f,
    val screenHeight: Float = 0f
) : GameState {
    override fun toString(): String = "FrenzyState(phase=$phase, score=$score, targets=${targets.size})"
}

enum class FrenzyPhase {
    IDLE, COUNTDOWN, PLAYING, ROUND_END
}

@dagger.hilt.android.lifecycle.HiltViewModel
class FrenzyViewModel @Inject constructor(
    private val statsRepo: GameStatsRepository,
    private val soundManager: SoundManager,
    private val hapticsManager: HapticsManager
) : BaseViewModel(), com.sillyarcade.core.architecture.GameViewModel<FrenzyState> {

    override val state = MutableStateFlow(FrenzyState())

    private var gameLoopJob: kotlinx.coroutines.Job? = null
    private val random = java.util.Random()
    private var targetIdCounter = 0
    private val TARGET_COLORS = listOf(0xFF00F5FF.toInt(), 0xFF00E676.toInt(), 0xFFFFEB3B.toInt(), 0xFFFF9F00.toInt(), 0xFFBC13FE.toInt())

    init {
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("frenzy")
            val playCount = statsRepo.getPlayCount("frenzy")
            state.update { it.copy(highScore = highScore, playCount = playCount) }
        }
    }

    override fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.Start -> startGame()
            is GameEvent.Restart -> restart()
            is GameEvent.Tap -> handleTap(event.x, event.y)
            is GameEvent.TimerTick -> handleTimerTick(event.elapsedMs)
            else -> {}
        }
    }

    override fun restart() {
        gameLoopJob?.cancel()
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("frenzy")
            val playCount = statsRepo.getPlayCount("frenzy")
            state.update { it.copy(
                phase = FrenzyPhase.IDLE,
                targets = emptyList(),
                score = 0,
                timeRemainingMs = 20000,
                combo = 0,
                maxCombo = 0,
                tapsTotal = 0,
                tapsHit = 0,
                countdown = 3,
                highScore = highScore,
                playCount = playCount
            )}
        }
    }

    private fun startGame() {
        val currentState = state.value
        if (currentState.phase != FrenzyPhase.IDLE) return
        if (currentState.screenWidth == 0f) return

        viewModelScope.launch {
            state.update { it.copy(phase = FrenzyPhase.COUNTDOWN, countdown = 3) }
            soundManager.play(SoundId.COUNTDOWN)
            hapticsManager.trigger(HapticPattern.COUNTDOWN_TICK)
            delay(1000)
            state.update { it.copy(countdown = 2) }
            soundManager.play(SoundId.COUNTDOWN)
            hapticsManager.trigger(HapticPattern.COUNTDOWN_TICK)
            delay(1000)
            state.update { it.copy(countdown = 1) }
            soundManager.play(SoundId.COUNTDOWN)
            hapticsManager.trigger(HapticPattern.COUNTDOWN_TICK)
            delay(1000)
            soundManager.play(SoundId.GO)
            hapticsManager.trigger(HapticPattern.MEDIUM_TAP)

            targetIdCounter = 0
            state.update { it.copy(phase = FrenzyPhase.PLAYING, timeRemainingMs = 20000, countdown = 0) }
            spawnInitialTargets()
            startGameLoop()
        }
    }

    private fun spawnInitialTargets() {
        val currentState = state.value
        val targets = mutableListOf<FrenzyTarget>()
        for (i in 0..4) {
            targets.add(spawnTarget(currentState.screenWidth, currentState.screenHeight))
        }
        state.update { it.copy(targets = targets) }
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastTime = System.currentTimeMillis()
            while (state.value.phase == FrenzyPhase.PLAYING) {
                val now = System.currentTimeMillis()
                val dt = (now - lastTime) / 1000f
                lastTime = now

                val newTimeRemaining = max(0, state.value.timeRemainingMs - (now - lastTime).toLong())
                if (newTimeRemaining <= 0) {
                    endGame()
                    break
                }

                updateTargets(dt)
                maybeSpawnTarget()

                state.update { it.copy(timeRemainingMs = newTimeRemaining) }
                delay(16)
            }
        }
    }

    private fun updateTargets(dt: Float) {
        val currentState = state.value
        val newTargets = currentState.targets.map { target ->
            if (!target.isActive) return@map target

            var newX = target.x + target.vx * dt
            var newY = target.y + target.vy * dt
            var newVx = target.vx
            var newVy = target.vy

            // Bounce off walls
            val margin = target.radius
            if (newX - margin < 0 || newX + margin > currentState.screenWidth) {
                newVx = -newVx
                newX = newX.coerceIn(margin, currentState.screenWidth - margin)
            }
            if (newY - margin < 0 || newY + margin > currentState.screenHeight) {
                newVy = -newVy
                newY = newY.coerceIn(margin, currentState.screenHeight - margin)
            }

            val age = System.currentTimeMillis() - target.spawnTime
            if (age > target.maxLife) {
                // Target expired - penalty for normal targets
                if (target.targetType == TargetType.NORMAL || target.targetType == TargetType.BONUS) {
                    soundManager.play(SoundId.POP)
                    hapticsManager.trigger(HapticPattern.LIGHT_TAP)
                    // Small penalty handled in UI
                }
                return@map target.copy(isActive = false)
            }

            target.copy(x = newX, y = newY, vx = newVx, vy = newVy)
        }.filter { it.isActive }

        state.update { it.copy(targets = newTargets) }
    }

    private fun maybeSpawnTarget() {
        val currentState = state.value
        val targetCount = currentState.targets.size
        val maxTargets = (8 + (20000 - currentState.timeRemainingMs) / 2500).toInt()
        val spawnChance = 0.02 + (1f - currentState.timeRemainingMs / 20000f) * 0.05

        if (targetCount < maxTargets && random.nextFloat() < spawnChance) {
            val newTarget = spawnTarget(currentState.screenWidth, currentState.screenHeight)
            state.update { it.copy(targets = it.targets + newTarget) }
        }
    }

    private fun spawnTarget(screenWidth: Float, screenHeight: Float): FrenzyTarget {
        val rand = random.nextFloat()
        val targetType: TargetType
        val color: Int
        val radius: Float
        val maxLife: Long
        val speed: Float

        when {
            rand < 0.55 -> { // Normal
                targetType = TargetType.NORMAL
                color = TARGET_COLORS[random.nextInt(TARGET_COLORS.size)]
                radius = 35f + random.nextFloat() * 25f
                maxLife = (3000 + random.nextInt(2000)).toLong()
                speed = 150f + random.nextFloat() * 200f
            }
            rand < 0.7 -> { // Bonus
                targetType = TargetType.BONUS
                color = 0xFF00E676.toInt()
                radius = 30f + random.nextFloat() * 20f
                maxLife = (2000 + random.nextInt(1500)).toLong()
                speed = 200f + random.nextFloat() * 250f
            }
            rand < 0.8 -> { // Penalty (decoy)
                targetType = TargetType.PENALTY
                color = 0xFFFF1744.toInt()
                radius = 40f + random.nextFloat() * 20f
                maxLife = (4000 + random.nextInt(2000)).toLong()
                speed = 100f + random.nextFloat() * 150f
            }
            rand < 0.9 -> { // Decoy (looks like normal but penalizes)
                targetType = TargetType.DECOY
                color = TARGET_COLORS[random.nextInt(TARGET_COLORS.size)]
                radius = 35f + random.nextFloat() * 25f
                maxLife = (3000 + random.nextInt(2000)).toLong()
                speed = 150f + random.nextFloat() * 200f
            }
            else -> { // Split
                targetType = TargetType.SPLIT
                color = 0xFFBC13FE.toInt()
                radius = 45f + random.nextFloat() * 20f
                maxLife = (3500 + random.nextInt(1500)).toLong()
                speed = 180f + random.nextFloat() * 220f
            }
        }

        val margin = radius + 20f
        val x = margin + random.nextFloat() * (screenWidth - 2 * margin)
        val y = margin + random.nextFloat() * (screenHeight - 2 * margin)
        val angle = random.nextFloat() * 2f * PI.toFloat()
        val vx = cos(angle) * speed
        val vy = sin(angle) * speed

        return FrenzyTarget(
            id = targetIdCounter++,
            x = x,
            y = y,
            radius = radius,
            vx = vx,
            vy = vy,
            color = color,
            targetType = targetType,
            spawnTime = System.currentTimeMillis(),
            maxLife = maxLife
        )
    }

    private fun handleTap(x: Float, y: Float) {
        val currentState = state.value
        if (currentState.phase != FrenzyPhase.PLAYING) return

        var hitAny = false
        var newScore = currentState.score
        var newCombo = currentState.combo
        var newMaxCombo = currentState.maxCombo
        var newTapsTotal = currentState.tapsTotal + 1
        var newTapsHit = currentState.tapsHit
        val newTargets = currentState.targets.toMutableList()

        for (i in newTargets.indices) {
            val target = newTargets[i]
            if (!target.isActive) continue

            val dx = x - target.x
            val dy = y - target.y
            val dist = sqrt(dx * dx + dy * dy)

            if (dist <= target.radius) {
                hitAny = true
                newTapsHit++

                when (target.targetType) {
                    TargetType.NORMAL -> {
                        val points = 100 + newCombo * 20
                        newScore += points
                        newCombo++
                        newMaxCombo = max(newMaxCombo, newCombo)
                        soundManager.play(SoundId.SUCCESS)
                        hapticsManager.trigger(HapticPattern.SUCCESS)
                        showFloatingScore("+$points", ArcadeColors.Game3Color)
                    }
                    TargetType.BONUS -> {
                        val points = 300 + newCombo * 50
                        newScore += points
                        newCombo++
                        newMaxCombo = max(newMaxCombo, newCombo)
                        soundManager.play(SoundId.PERFECT)
                        hapticsManager.trigger(HapticPattern.PERFECT)
                        showFloatingScore("+$points BONUS!", ArcadeColors.AccentLime)
                    }
                    TargetType.PENALTY -> {
                        newScore = max(0, newScore - 150)
                        newCombo = 0
                        soundManager.play(SoundId.FAIL)
                        hapticsManager.trigger(HapticPattern.FAILURE)
                        showFloatingScore("-150 PENALTY!", Color.Red)
                    }
                    TargetType.DECOY -> {
                        newScore = max(0, newScore - 100)
                        newCombo = 0
                        soundManager.play(SoundId.FAIL)
                        hapticsManager.trigger(HapticPattern.FAILURE)
                        showFloatingScore("-100 DECOY!", Color.Red)
                    }
                    TargetType.SPLIT -> {
                        val points = 200
                        newScore += points
                        newCombo++
                        newMaxCombo = max(newMaxCombo, newCombo)
                        soundManager.play(SoundId.PERFECT)
                        hapticsManager.trigger(HapticPattern.PERFECT)
                        showFloatingScore("+$points SPLIT!", ArcadeColors.Game5Color)

                        // Spawn two smaller targets
                        for (j in 0..1) {
                            val angle = random.nextFloat() * 2f * PI.toFloat()
                            val speed = 200f + random.nextFloat() * 150f
                            newTargets.add(FrenzyTarget(
                                id = targetIdCounter++,
                                x = target.x,
                                y = target.y,
                                radius = target.radius * 0.6f,
                                vx = cos(angle) * speed,
                                vy = sin(angle) * speed,
                                color = 0xFFBC13FE.toInt(),
                                targetType = TargetType.NORMAL,
                                spawnTime = System.currentTimeMillis(),
                                maxLife = 2000L
                            ))
                        }
                    }
                }

                newTargets[i] = target.copy(isActive = false)
                break
            }
        }

        if (!hitAny) {
            newCombo = 0
            soundManager.play(SoundId.TAP)
            hapticsManager.trigger(HapticPattern.LIGHT_TAP)
        }

        state.update { it.copy(
            targets = newTargets.filter { it.isActive },
            score = newScore,
            combo = newCombo,
            maxCombo = newMaxCombo,
            tapsTotal = newTapsTotal,
            tapsHit = newTapsHit
        )}
    }

    private fun showFloatingScore(text: String, color: Color) {
        // This would be handled by the UI layer
    }

    private fun handleTimerTick(elapsedMs: Long) {
        // Handled in game loop
    }

    private fun endGame() {
        val currentState = state.value
        val finalScore = currentState.score
        val isNewHighScore = finalScore > currentState.highScore

        val accuracy = if (currentState.tapsTotal > 0) currentState.tapsHit.toFloat() / currentState.tapsTotal else 0f
        val rating = when {
            finalScore >= 15000 && accuracy > 0.8 -> Rating.PERFECT
            finalScore >= 10000 && accuracy > 0.7 -> Rating.GREAT
            finalScore >= 5000 && accuracy > 0.6 -> Rating.GOOD
            finalScore >= 2000 -> Rating.OK
            finalScore >= 500 -> Rating.POOR
            else -> Rating.DISASTER
        }

        soundManager.play(when (rating) {
            Rating.PERFECT -> SoundId.PERFECT
            Rating.GREAT -> SoundId.GREAT
            Rating.GOOD -> SoundId.GOOD
            else -> SoundId.FAIL
        })
        hapticsManager.trigger(when (rating) {
            Rating.PERFECT -> HapticPattern.PERFECT
            Rating.GREAT, Rating.GOOD -> HapticPattern.SUCCESS
            else -> HapticPattern.FAILURE
        })

        gameLoopJob?.cancel()

        viewModelScope.launch {
            val newPlayCount = statsRepo.incrementPlayCount("frenzy")
            if (isNewHighScore) {
                statsRepo.setHighScore("frenzy", finalScore)
            }
            statsRepo.addToTotalScore("frenzy", finalScore)
            statsRepo.setBestRating("frenzy", rating)

            state.update { it.copy(
                phase = FrenzyPhase.ROUND_END,
                score = finalScore,
                highScore = if (isNewHighScore) finalScore else it.highScore,
                playCount = newPlayCount
            )}
        }
    }
}