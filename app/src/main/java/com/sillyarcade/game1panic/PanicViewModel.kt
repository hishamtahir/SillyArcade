package com.sillyarcade.game1panic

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.max

data class PanicState(
    val phase: PanicPhase = PanicPhase.IDLE,
    val score: Int = 0,
    val timeRemainingMs: Long = 0,
    val targetWindow: TargetWindow? = null,
    val buttonState: ButtonState = ButtonState.IDLE,
    val fakeoutActive: Boolean = false,
    val countdown: Int = 3,
    val roundNumber: Int = 1,
    val highScore: Int = 0,
    val playCount: Int = 0
) : GameState {
    override fun toString(): String = "PanicState(phase=$phase, score=$score, timeRemainingMs=$timeRemainingMs)"
}

enum class PanicPhase {
    IDLE, COUNTDOWN, PLAYING, ROUND_END, GAME_OVER
}

enum class ButtonState {
    IDLE, ARMED, FAKEOUT, COOLDOWN
}

data class TargetWindow(
    val startMs: Long,
    val endMs: Long,
    val isFakeout: Boolean = false
)

@dagger.hilt.android.lifecycle.HiltViewModel
class PanicViewModel @Inject constructor(
    private val statsRepo: GameStatsRepository,
    private val soundManager: SoundManager,
    private val hapticsManager: HapticsManager
) : BaseViewModel(), com.sillyarcade.core.architecture.GameViewModel<PanicState> {

    override val state = MutableStateFlow(PanicState())

    private var gameStartTime = 0L
    private var lastWindowEnd = 0L
    private val ROUND_DURATION_MS = 15000L
    private val WINDOW_BASE_DURATION = 800L
    private val FAKEOUT_CHANCE = 0.3
    private val random = java.util.Random()

    init {
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("panic")
            val playCount = statsRepo.getPlayCount("panic")
            state.update { it.copy(highScore = highScore, playCount = playCount) }
        }
    }

    override fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.Start -> startGame()
            is GameEvent.Restart -> restart()
            is GameEvent.Tap -> handleTap()
            is GameEvent.TimerTick -> handleTimerTick(event.elapsedMs)
            else -> {}
        }
    }

    override fun restart() {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("panic")
            val playCount = statsRepo.getPlayCount("panic")
            state.update { it.copy(
                phase = PanicPhase.IDLE,
                score = 0,
                timeRemainingMs = ROUND_DURATION_MS,
                targetWindow = null,
                buttonState = ButtonState.IDLE,
                fakeoutActive = false,
                countdown = 3,
                roundNumber = 1,
                highScore = highScore,
                playCount = playCount
            )}
        }
    }

    private fun startGame() {
        val currentState = state.value
        if (currentState.phase != PanicPhase.IDLE) return

        viewModelScope.launch {
            state.update { it.copy(phase = PanicPhase.COUNTDOWN, countdown = 3) }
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
            gameStartTime = System.currentTimeMillis()
            state.update { it.copy(phase = PanicPhase.PLAYING, timeRemainingMs = ROUND_DURATION_MS, countdown = 0) }
            scheduleNextWindow()
        }
    }

    private fun handleTimerTick(elapsedMs: Long) {
        val currentState = state.value
        if (currentState.phase != PanicPhase.PLAYING) return

        val timeRemaining = max(0, ROUND_DURATION_MS - (System.currentTimeMillis() - gameStartTime))
        val now = System.currentTimeMillis()

        state.update { it.copy(timeRemainingMs = timeRemaining) }

        if (timeRemaining <= 0) {
            endRound()
            return
        }

        currentState.targetWindow?.let { window ->
            if (now >= window.startMs && now <= window.endMs && currentState.buttonState != ButtonState.COOLDOWN) {
                state.update { it.copy(buttonState = if (window.isFakeout) ButtonState.FAKEOUT else ButtonState.ARMED) }
            } else if (now > window.endMs) {
                if (currentState.buttonState == ButtonState.ARMED) {
                    // Missed the window
                    handleMiss()
                }
                state.update { it.copy(buttonState = ButtonState.COOLDOWN, targetWindow = null) }
                scheduleNextWindow()
            }
        }
    }

    private fun handleTap() {
        val currentState = state.value
        if (currentState.phase != PanicPhase.PLAYING) return

        currentState.targetWindow?.let { window ->
            val now = System.currentTimeMillis()
            if (now >= window.startMs && now <= window.endMs) {
                if (window.isFakeout) {
                    // Tapped during fakeout - penalty!
                    handleFakeoutTap()
                } else {
                    // Successful tap!
                    handleSuccessfulTap(window)
                }
            }
        }
    }

    private fun handleSuccessfulTap(window: TargetWindow) {
        val currentState = state.value
        val now = System.currentTimeMillis()
        val windowCenter = (window.startMs + window.endMs) / 2
        val deviation = abs(now - windowCenter)
        val windowHalfDuration = (window.endMs - window.startMs) / 2

        val precision = 1f - (deviation.toFloat() / windowHalfDuration).coerceIn(0f, 1f)
        val basePoints = 100
        val bonusPoints = (precision * 200).toInt()
        val speedBonus = max(0f, (1f - (currentState.timeRemainingMs.toFloat() / ROUND_DURATION_MS.toFloat())) * 100f).toInt()
        val pointsEarned = basePoints + bonusPoints + speedBonus

        soundManager.play(SoundId.SUCCESS)
        hapticsManager.trigger(HapticPattern.SUCCESS)

        state.update { it.copy(
            score = it.score + pointsEarned,
            buttonState = ButtonState.COOLDOWN,
            targetWindow = null
        )}

        scheduleNextWindow()
    }

    private fun handleFakeoutTap() {
        soundManager.play(SoundId.FAIL)
        hapticsManager.trigger(HapticPattern.FAILURE)

        state.update { it.copy(
            score = max(0, it.score - 150),
            buttonState = ButtonState.COOLDOWN,
            targetWindow = null
        )}

        scheduleNextWindow()
    }

    private fun handleMiss() {
        soundManager.play(SoundId.POP)
        hapticsManager.trigger(HapticPattern.LIGHT_TAP)

        state.update { it.copy(
            score = max(0, it.score - 50)
        )}
    }

    private fun scheduleNextWindow() {
        val currentState = state.value
        if (currentState.phase != PanicPhase.PLAYING) return

        val now = System.currentTimeMillis()
        val timeRemaining = ROUND_DURATION_MS - (now - gameStartTime)
        if (timeRemaining <= 0) {
            endRound()
            return
        }

        val minDelay = 500L
        val maxDelay = min(2000L, timeRemaining / 3)
        val delay = if (maxDelay > minDelay) minDelay + (random.nextDouble() * (maxDelay - minDelay)).toLong() else minDelay

        val isFakeout = random.nextFloat() < FAKEOUT_CHANCE
        val windowDuration = (WINDOW_BASE_DURATION * (0.7 + random.nextFloat() * 0.6)).toLong()
        val windowStart = now + delay
        val windowEnd = windowStart + windowDuration

        lastWindowEnd = windowEnd

        viewModelScope.launch {
            delay(delay)
            val latestState = state.value
            if (latestState.phase == PanicPhase.PLAYING) {
                state.update { it.copy(
                    targetWindow = TargetWindow(windowStart, windowEnd, isFakeout),
                    buttonState = ButtonState.IDLE,
                    fakeoutActive = isFakeout
                )}
                if (isFakeout) {
                    soundManager.play(SoundId.WOBBLE)
                    hapticsManager.trigger(HapticPattern.WARNING)
                }
            }
        }
    }

    private fun endRound() {
        val currentState = state.value
        val finalScore = currentState.score
        val isNewHighScore = finalScore > currentState.highScore

        val rating = when {
            finalScore >= 5000 -> Rating.PERFECT
            finalScore >= 3500 -> Rating.GREAT
            finalScore >= 2000 -> Rating.GOOD
            finalScore >= 1000 -> Rating.OK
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

        viewModelScope.launch {
            val newPlayCount = statsRepo.incrementPlayCount("panic")
            if (isNewHighScore) {
                statsRepo.setHighScore("panic", finalScore)
            }
            statsRepo.addToTotalScore("panic", finalScore)
            statsRepo.setBestRating("panic", rating)

            state.update { it.copy(
                phase = PanicPhase.ROUND_END,
                score = finalScore,
                highScore = if (isNewHighScore) finalScore else it.highScore,
                playCount = newPlayCount
            )}
        }
    }
}