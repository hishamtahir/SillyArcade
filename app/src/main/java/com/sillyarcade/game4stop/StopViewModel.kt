package com.sillyarcade.game4stop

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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.max

data class StopState(
    val phase: StopPhase = StopPhase.IDLE,
    val meterValue: Float = 0f, // 0 to 1
    val meterSpeed: Float = 0f,
    val targetValue: Float = 0.5f,
    val hiddenZoneStart: Float = 0f,
    val hiddenZoneEnd: Float = 0f,
    val isHidden: Boolean = false,
    val score: Int = 0,
    val round: Int = 1,
    val maxRounds: Int = 5,
    val roundScores: List<Int> = emptyList(),
    val roundRatings: List<Rating> = emptyList(),
    val highScore: Int = 0,
    val playCount: Int = 0,
    val countdown: Int = 3
) : GameState {
    override fun toString(): String = "StopState(phase=$phase, meterValue=$meterValue, round=$round)"
}

enum class StopPhase {
    IDLE, COUNTDOWN, PLAYING, ROUND_RESULT, ROUND_END
}

@dagger.hilt.android.lifecycle.HiltViewModel
class StopViewModel @Inject constructor(
    private val statsRepo: GameStatsRepository,
    private val soundManager: SoundManager,
    private val hapticsManager: HapticsManager
) : BaseViewModel(), com.sillyarcade.core.architecture.GameViewModel<StopState> {

    override val state = MutableStateFlow(StopState()).stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(), StopState()
    )

    private var gameLoopJob: kotlinx.coroutines.Job? = null
    private val random = java.util.Random()

    init {
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("stop")
            val playCount = statsRepo.getPlayCount("stop")
            state.update { it.copy(highScore = highScore, playCount = playCount) }
        }
    }

    override fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.Start -> startGame()
            is GameEvent.Restart -> restart()
            is GameEvent.Tap -> handleTap()
            is GameEvent.TimerTick -> updateMeter(event.elapsedMs.toFloat() / 1000f)
            else -> {}
        }
    }

    override fun restart() {
        gameLoopJob?.cancel()
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("stop")
            val playCount = statsRepo.getPlayCount("stop")
            state.update { it.copy(
                phase = StopPhase.IDLE,
                meterValue = 0f,
                meterSpeed = 0f,
                targetValue = 0.5f,
                hiddenZoneStart = 0f,
                hiddenZoneEnd = 0f,
                isHidden = false,
                score = 0,
                round = 1,
                roundScores = emptyList(),
                roundRatings = emptyList(),
                highScore = highScore,
                playCount = playCount,
                countdown = 3
            )}
        }
    }

    private fun startGame() {
        val currentState = state.value
        if (currentState.phase != StopPhase.IDLE) return

        viewModelScope.launch {
            state.update { it.copy(phase = StopPhase.COUNTDOWN, countdown = 3) }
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

            startRound()
        }
    }

    private fun startRound() {
        val currentState = state.value
        val round = currentState.round

        // Increase difficulty each round
        val baseSpeed = 0.3f + round * 0.08f
        val speedVariation = 0.1f + round * 0.03f
        val targetValue = 0.3f + random.nextFloat() * 0.4f // 0.3 to 0.7

        // Hidden zone appears in later rounds
        val hiddenZoneStart: Float
        val hiddenZoneEnd: Float
        val isHidden: Boolean

        if (round >= 3) {
            val zoneSize = 0.15f - (round - 3) * 0.02f
            hiddenZoneStart = targetValue - zoneSize / 2 + (random.nextFloat() - 0.5f) * 0.1f
            hiddenZoneEnd = hiddenZoneStart + zoneSize
            hiddenZoneStart = hiddenZoneStart.coerceIn(0.05f, 0.95f - zoneSize)
            hiddenZoneEnd = (hiddenZoneStart + zoneSize).coerceIn(hiddenZoneStart + 0.05f, 0.95f)
            isHidden = true
        } else {
            hiddenZoneStart = 0f
            hiddenZoneEnd = 0f
            isHidden = false
        }

        val meterSpeed = baseSpeed + (random.nextFloat() - 0.5f) * speedVariation * 2
        val direction = if (random.nextBoolean()) 1f else -1f

        state.update { it.copy(
            phase = StopPhase.PLAYING,
            meterValue = if (direction > 0) 0f else 1f,
            meterSpeed = meterSpeed * direction,
            targetValue = targetValue,
            hiddenZoneStart = hiddenZoneStart,
            hiddenZoneEnd = hiddenZoneEnd,
            isHidden = isHidden
        )}

        startGameLoop()
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            while (state.value.phase == StopPhase.PLAYING) {
                delay(16)
                val dt = 1f / 60f
                updateMeter(dt)
            }
        }
    }

    private fun updateMeter(dt: Float) {
        val currentState = state.value
        if (currentState.phase != StopPhase.PLAYING) return

        var newValue = currentState.meterValue + currentState.meterSpeed * dt

        // Bounce at edges
        if (newValue <= 0f) {
            newValue = 0f
            state.update { it.copy(meterValue = newValue, meterSpeed = abs(it.meterSpeed)) }
        } else if (newValue >= 1f) {
            newValue = 1f
            state.update { it.copy(meterValue = newValue, meterSpeed = -abs(it.meterSpeed)) }
        } else {
            state.update { it.copy(meterValue = newValue) }
        }
    }

    private fun handleTap() {
        val currentState = state.value
        if (currentState.phase != StopPhase.PLAYING) return

        val deviation = abs(currentState.meterValue - currentState.targetValue)
        val maxDeviation = 0.5f
        val normalizedDeviation = (deviation / maxDeviation).coerceIn(0f, 1f)

        val (roundScore, rating) = calculateScore(normalizedDeviation)

        soundManager.play(when (rating) {
            Rating.PERFECT -> SoundId.PERFECT
            Rating.GREAT -> SoundId.GREAT
            Rating.GOOD -> SoundId.GOOD
            Rating.OK -> SoundId.SUCCESS
            else -> SoundId.FAIL
        })
        hapticsManager.trigger(when (rating) {
            Rating.PERFECT -> HapticPattern.PERFECT
            Rating.GREAT, Rating.GOOD -> HapticPattern.SUCCESS
            Rating.OK -> HapticPattern.MEDIUM_TAP
            else -> HapticPattern.FAILURE
        })

        val newRoundScores = currentState.roundScores + roundScore
        val newRoundRatings = currentState.roundRatings + rating

        if (currentState.round >= currentState.maxRounds) {
            endGame(newRoundScores, newRoundRatings)
        } else {
            state.update { it.copy(
                phase = StopPhase.ROUND_RESULT,
                score = currentState.score + roundScore,
                roundScores = newRoundScores,
                roundRatings = newRoundRatings
            )}

            viewModelScope.launch {
                delay(1500)
                val nextState = state.value
                state.update { it.copy(round = nextState.round + 1) }
                startRound()
            }
        }
    }

    private fun calculateScore(deviation: Float): Pair<Int, Rating> {
        val rating = when {
            deviation <= 0.02f -> Rating.PERFECT
            deviation <= 0.05f -> Rating.GREAT
            deviation <= 0.1f -> Rating.GOOD
            deviation <= 0.2f -> Rating.OK
            deviation <= 0.35f -> Rating.POOR
            else -> Rating.DISASTER
        }

        val baseScore = when (rating) {
            Rating.PERFECT -> 1000
            Rating.GREAT -> 700
            Rating.GOOD -> 400
            Rating.OK -> 200
            Rating.POOR -> 50
            Rating.DISASTER -> 0
        }

        // Bonus for hidden zone rounds
        val hiddenBonus = if (state.value.isHidden) 200 else 0

        return (baseScore + hiddenScore) to rating
    }

    private fun endGame(roundScores: List<Int>, roundRatings: List<Rating>) {
        val finalScore = roundScores.sum()
        val currentState = state.value
        val isNewHighScore = finalScore > currentState.highScore

        val overallRating = when {
            finalScore >= 4000 -> Rating.PERFECT
            finalScore >= 3000 -> Rating.GREAT
            finalScore >= 2000 -> Rating.GOOD
            finalScore >= 1000 -> Rating.OK
            finalScore >= 400 -> Rating.POOR
            else -> Rating.DISASTER
        }

        soundManager.play(when (overallRating) {
            Rating.PERFECT -> SoundId.PERFECT
            Rating.GREAT -> SoundId.GREAT
            Rating.GOOD -> SoundId.GOOD
            else -> SoundId.FAIL
        })
        hapticsManager.trigger(when (overallRating) {
            Rating.PERFECT -> HapticPattern.PERFECT
            Rating.GREAT, Rating.GOOD -> HapticPattern.SUCCESS
            else -> HapticPattern.FAILURE
        })

        gameLoopJob?.cancel()

        viewModelScope.launch {
            val newPlayCount = statsRepo.incrementPlayCount("stop")
            if (isNewHighScore) {
                statsRepo.setHighScore("stop", finalScore)
            }
            statsRepo.addToTotalScore("stop", finalScore)
            statsRepo.setBestRating("stop", overallRating)

            state.update { it.copy(
                phase = StopPhase.ROUND_END,
                score = finalScore,
                roundScores = roundScores,
                roundRatings = roundRatings,
                highScore = if (isNewHighScore) finalScore else it.highScore,
                playCount = newPlayCount
            )}
        }
    }
}