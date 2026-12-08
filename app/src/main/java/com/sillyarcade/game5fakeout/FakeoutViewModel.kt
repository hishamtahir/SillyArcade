package com.sillyarcade.game5fakeout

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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.min
import kotlin.math.max

data class FakeoutCue(
    val id: Int,
    val cueType: CueType,
    val direction: Direction,
    val color: Int,
    val displayTime: Long,
    val responseWindow: Long,
    val isFakeout: Boolean,
    val ruleFlip: Boolean = false
)

enum class CueType {
    ARROW, COLOR, TEXT, SHAPE, FLIP
}

enum class Direction {
    UP, DOWN, LEFT, RIGHT, TAP, HOLD
}

data class FakeoutState(
    val phase: FakeoutPhase = FakeoutPhase.IDLE,
    val currentCue: FakeoutCue? = null,
    val nextCue: FakeoutCue? = null,
    val score: Int = 0,
    val streak: Int = 0,
    val maxStreak: Int = 0,
    val timeRemainingMs: Long = 30000,
    val correctResponses: Int = 0,
    val totalResponses: Int = 0,
    val fakeoutsCaught: Int = 0,
    val fakeoutsMissed: Int = 0,
    val highScore: Int = 0,
    val playCount: Int = 0,
    val countdown: Int = 3,
    val currentRule: Rule = Rule.NORMAL,
    val ruleFlipActive: Boolean = false,
    val ruleFlipEndTime: Long = 0
) : GameState {
    override fun toString(): String = "FakeoutState(phase=$phase, score=$score, streak=$streak)"
}

enum class FakeoutPhase {
    IDLE, COUNTDOWN, PLAYING, ROUND_END
}

enum class Rule {
    NORMAL, REVERSED, SWAPPED, INVERTED
}

@dagger.hilt.android.lifecycle.HiltViewModel
class FakeoutViewModel @Inject constructor(
    private val statsRepo: GameStatsRepository,
    private val soundManager: SoundManager,
    private val hapticsManager: HapticsManager
) : BaseViewModel(), com.sillyarcade.core.architecture.GameViewModel<FakeoutState> {

    override val state = MutableStateFlow(FakeoutState())

    private var gameLoopJob: kotlinx.coroutines.Job? = null
    private val random = java.util.Random()
    private var cueIdCounter = 0
    private var lastCueTime = 0L
    private var pendingCue: FakeoutCue? = null

    init {
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("fakeout")
            val playCount = statsRepo.getPlayCount("fakeout")
            state.update { it.copy(highScore = highScore, playCount = playCount) }
        }
    }

    override fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.Start -> startGame()
            is GameEvent.Restart -> restart()
            is GameEvent.Tap -> handleTap(event.x, event.y)
            is GameEvent.LongPress -> handleHold()
            is GameEvent.TimerTick -> handleTimerTick(event.elapsedMs)
            else -> {}
        }
    }

    override fun restart() {
        gameLoopJob?.cancel()
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("fakeout")
            val playCount = statsRepo.getPlayCount("fakeout")
            state.update { it.copy(
                phase = FakeoutPhase.IDLE,
                currentCue = null,
                nextCue = null,
                score = 0,
                streak = 0,
                maxStreak = 0,
                timeRemainingMs = 30000,
                correctResponses = 0,
                totalResponses = 0,
                fakeoutsCaught = 0,
                fakeoutsMissed = 0,
                countdown = 3,
                currentRule = Rule.NORMAL,
                ruleFlipActive = false,
                ruleFlipEndTime = 0
            )}
        }
    }

    private fun startGame() {
        val currentState = state.value
        if (currentState.phase != FakeoutPhase.IDLE) return

        viewModelScope.launch {
            state.update { it.copy(phase = FakeoutPhase.COUNTDOWN, countdown = 3) }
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

            cueIdCounter = 0
            lastCueTime = System.currentTimeMillis()
            state.update { it.copy(phase = FakeoutPhase.PLAYING, timeRemainingMs = 30000, countdown = 0, currentRule = Rule.NORMAL) }
            spawnNextCue()
            startGameLoop()
        }
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            while (state.value.phase == FakeoutPhase.PLAYING) {
                delay(16)
                val now = System.currentTimeMillis()
                val dt = (now - lastCueTime) / 1000f
                lastCueTime = now

                val newTimeRemaining = max(0, state.value.timeRemainingMs - (now - lastCueTime).toLong())
                if (newTimeRemaining <= 0) {
                    endGame()
                    break
                }

                checkCueTimeout()
                maybeFlipRule()

                state.update { it.copy(timeRemainingMs = newTimeRemaining) }
            }
        }
    }

    private fun spawnNextCue() {
        val currentState = state.value
        val difficulty = 1f - currentState.timeRemainingMs / 30000f
        val baseInterval = (800f - difficulty * 400f).toLong()
        val interval = baseInterval + (random.nextDouble() * 200 - 100).toLong()

        val isFakeout = random.nextFloat() < (0.15 + difficulty * 0.25)
        val cueType = when {
            random.nextFloat() < 0.4 -> CueType.ARROW
            random.nextFloat() < 0.6 -> CueType.COLOR
            random.nextFloat() < 0.8 -> CueType.TEXT
            random.nextFloat() < 0.9 -> CueType.SHAPE
            else -> CueType.FLIP
        }

        val direction = Direction.values()[random.nextInt(Direction.values().size)]
        val color = when (random.nextInt(4)) {
            0 -> 0xFF00F5FF.toInt()
            1 -> 0xFF00E676.toInt()
            2 -> 0xFFFFEB3B.toInt()
            else -> 0xFFFF1744.toInt()
        }

        val displayTime = (1000 - difficulty * 300).toLong().coerceIn(300, 800)
        val responseWindow = (1200 - difficulty * 500).toLong().coerceIn(400, 1000)

        val ruleFlip = cueType == CueType.FLIP || (random.nextFloat() < 0.1 && difficulty > 0.5)

        val cue = FakeoutCue(
            id = cueIdCounter++,
            cueType = cueType,
            direction = direction,
            color = color,
            displayTime = displayTime,
            responseWindow = responseWindow,
            isFakeout = isFakeout,
            ruleFlip = ruleFlip
        )

        pendingCue = cue

        viewModelScope.launch {
            delay(interval)
            val latestState = state.value
            if (latestState.phase == FakeoutPhase.PLAYING) {
                state.update { it.copy(currentCue = pendingCue, nextCue = generateNextCuePreview()) }
                soundManager.play(SoundId.UI_CLICK)
                hapticsManager.trigger(HapticPattern.UI_SELECT)

                // Auto-expire cue
                viewModelScope.launch {
                    delay(cue.displayTime + cue.responseWindow)
                    val checkState = state.value
                    if (checkState.phase == FakeoutPhase.PLAYING && checkState.currentCue?.id == cue.id) {
                        handleCueTimeout(cue)
                    }
                }
            }
        }
    }

    private fun generateNextCuePreview(): FakeoutCue {
        val isFakeout = random.nextFloat() < 0.2
        val cueType = CueType.values()[random.nextInt(CueType.values().size)]
        val direction = Direction.values()[random.nextInt(Direction.values().size)]
        val color = when (random.nextInt(4)) {
            0 -> 0xFF00F5FF.toInt()
            1 -> 0xFF00E676.toInt()
            2 -> 0xFFFFEB3B.toInt()
            else -> 0xFFFF1744.toInt()
        }

        return FakeoutCue(
            id = -1,
            cueType = cueType,
            direction = direction,
            color = color,
            displayTime = 500,
            responseWindow = 800,
            isFakeout = isFakeout
        )
    }

    private fun checkCueTimeout() {
        val currentState = state.value
        currentState.currentCue?.let { cue ->
            val elapsed = System.currentTimeMillis() - lastCueTime
            if (elapsed > cue.displayTime + cue.responseWindow) {
                handleCueTimeout(cue)
            }
        }
    }

    private fun handleCueTimeout(cue: FakeoutCue) {
        val currentState = state.value
        if (currentState.currentCue?.id != cue.id) return

        var newScore = currentState.score
        var newStreak = 0
        var newCorrect = currentState.correctResponses
        var newTotal = currentState.totalResponses + 1
        var newFakeoutsMissed = currentState.fakeoutsMissed

        if (!cue.isFakeout) {
            // Missed a real cue
            newScore = max(0, newScore - 50)
            soundManager.play(SoundId.FAIL)
            hapticsManager.trigger(HapticPattern.FAILURE)
        } else {
            // Correctly ignored fakeout
            newFakeoutsMissed++
            newScore += 25
            soundManager.play(SoundId.POP)
            hapticsManager.trigger(HapticPattern.LIGHT_TAP)
        }

        state.update { it.copy(
            currentCue = null,
            score = newScore,
            streak = newStreak,
            correctResponses = newCorrect,
            totalResponses = newTotal,
            fakeoutsMissed = newFakeoutsMissed
        )}

        spawnNextCue()
    }

    private fun maybeFlipRule() {
        val currentState = state.value
        if (currentState.ruleFlipActive && System.currentTimeMillis() > currentState.ruleFlipEndTime) {
            state.update { it.copy(ruleFlipActive = false, currentRule = Rule.NORMAL) }
        }
    }

    private fun handleTap(x: Float, y: Float) {
        val currentState = state.value
        if (currentState.phase != FakeoutPhase.PLAYING) return
        if (currentState.currentCue == null) return

        val cue = currentState.currentCue!!
        val now = System.currentTimeMillis()
        val elapsed = now - lastCueTime

        if (elapsed < cue.displayTime) return // Too early
        if (elapsed > cue.displayTime + cue.responseWindow) return // Too late (handled by timeout)

        val requiredAction = getRequiredAction(cue, currentState.currentRule)
        val playerAction = Direction.TAP

        val isCorrect = playerAction == requiredAction

        var newScore = currentState.score
        var newStreak = currentState.streak
        var newMaxStreak = currentState.maxStreak
        var newCorrect = currentState.correctResponses
        var newTotal = currentState.totalResponses + 1
        var newFakeoutsCaught = currentState.fakeoutsCaught
        var newFakeoutsMissed = currentState.fakeoutsMissed

        if (cue.isFakeout) {
            if (!isCorrect) {
                // Correctly ignored fakeout
                newFakeoutsCaught++
                newScore += 50
                newStreak++
                newMaxStreak = max(newMaxStreak, newStreak)
                newCorrect++
                soundManager.play(SoundId.SUCCESS)
                hapticsManager.trigger(HapticPattern.SUCCESS)
            } else {
                // Fell for fakeout!
                newScore = max(0, newScore - 100)
                newStreak = 0
                newFakeoutsMissed++
                soundManager.play(SoundId.FAIL)
                hapticsManager.trigger(HapticPattern.FAILURE)
            }
        } else {
            if (isCorrect) {
                // Correct response
                newScore += 100 + newStreak * 20
                newStreak++
                newMaxStreak = max(newMaxStreak, newStreak)
                newCorrect++
                soundManager.play(SoundId.SUCCESS)
                hapticsManager.trigger(HapticPattern.SUCCESS)
            } else {
                // Wrong response
                newScore = max(0, newScore - 50)
                newStreak = 0
                soundManager.play(SoundId.FAIL)
                hapticsManager.trigger(HapticPattern.FAILURE)
            }
        }

        // Handle rule flip
        var newRule = currentState.currentRule
        var newRuleFlipActive = currentState.ruleFlipActive
        var newRuleFlipEndTime = currentState.ruleFlipEndTime
        if (cue.ruleFlip) {
            newRule = Rule.values()[random.nextInt(Rule.values().size - 1) + 1] // Not NORMAL
            newRuleFlipActive = true
            newRuleFlipEndTime = System.currentTimeMillis() + 5000
            soundManager.play(SoundId.WOBBLE)
            hapticsManager.trigger(HapticPattern.WARNING)
        }

        state.update { it.copy(
            currentCue = null,
            score = newScore,
            streak = newStreak,
            maxStreak = newMaxStreak,
            correctResponses = newCorrect,
            totalResponses = newTotal,
            fakeoutsCaught = newFakeoutsCaught,
            fakeoutsMissed = newFakeoutsMissed,
            currentRule = newRule,
            ruleFlipActive = newRuleFlipActive,
            ruleFlipEndTime = newRuleFlipEndTime
        )}

        spawnNextCue()
    }

    private fun handleHold() {
        val currentState = state.value
        if (currentState.phase != FakeoutPhase.PLAYING) return
        if (currentState.currentCue == null) return

        val cue = currentState.currentCue!!
        val now = System.currentTimeMillis()
        val elapsed = now - lastCueTime

        if (elapsed < cue.displayTime) return
        if (elapsed > cue.displayTime + cue.responseWindow) return

        val requiredAction = getRequiredAction(cue, currentState.currentRule)
        val playerAction = Direction.HOLD

        val isCorrect = playerAction == requiredAction

        // Similar logic to handleTap but for HOLD
        handleResponse(isCorrect, cue, Direction.HOLD)
    }

    private fun handleResponse(isCorrect: Boolean, cue: FakeoutCue, playerAction: Direction) {
        val currentState = state.value
        if (currentState.currentCue?.id != cue.id) return

        var newScore = currentState.score
        var newStreak = currentState.streak
        var newMaxStreak = currentState.maxStreak
        var newCorrect = currentState.correctResponses
        var newTotal = currentState.totalResponses + 1
        var newFakeoutsCaught = currentState.fakeoutsCaught
        var newFakeoutsMissed = currentState.fakeoutsMissed

        if (cue.isFakeout) {
            if (!isCorrect) {
                newFakeoutsCaught++
                newScore += 50
                newStreak++
                newMaxStreak = max(newMaxStreak, newStreak)
                newCorrect++
                soundManager.play(SoundId.SUCCESS)
                hapticsManager.trigger(HapticPattern.SUCCESS)
            } else {
                newScore = max(0, newScore - 100)
                newStreak = 0
                newFakeoutsMissed++
                soundManager.play(SoundId.FAIL)
                hapticsManager.trigger(HapticPattern.FAILURE)
            }
        } else {
            if (isCorrect) {
                newScore += 100 + newStreak * 20
                newStreak++
                newMaxStreak = max(newMaxStreak, newStreak)
                newCorrect++
                soundManager.play(SoundId.SUCCESS)
                hapticsManager.trigger(HapticPattern.SUCCESS)
            } else {
                newScore = max(0, newScore - 50)
                newStreak = 0
                soundManager.play(SoundId.FAIL)
                hapticsManager.trigger(HapticPattern.FAILURE)
            }
        }

        var newRule = currentState.currentRule
        var newRuleFlipActive = currentState.ruleFlipActive
        var newRuleFlipEndTime = currentState.ruleFlipEndTime
        if (cue.ruleFlip) {
            newRule = Rule.values()[random.nextInt(Rule.values().size - 1) + 1]
            newRuleFlipActive = true
            newRuleFlipEndTime = System.currentTimeMillis() + 5000
            soundManager.play(SoundId.WOBBLE)
            hapticsManager.trigger(HapticPattern.WARNING)
        }

        state.update { it.copy(
            currentCue = null,
            score = newScore,
            streak = newStreak,
            maxStreak = newMaxStreak,
            correctResponses = newCorrect,
            totalResponses = newTotal,
            fakeoutsCaught = newFakeoutsCaught,
            fakeoutsMissed = newFakeoutsMissed,
            currentRule = newRule,
            ruleFlipActive = newRuleFlipActive,
            ruleFlipEndTime = newRuleFlipEndTime
        )}

        spawnNextCue()
    }

    private fun getRequiredAction(cue: FakeoutCue, rule: Rule): Direction {
        var action = cue.direction

        when (rule) {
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
            Rule.NORMAL -> action
        }

        return action
    }

    private fun handleTimerTick(elapsedMs: Long) {
        // Handled in game loop
    }

    private fun endGame() {
        val currentState = state.value
        val finalScore = currentState.score
        val isNewHighScore = finalScore > currentState.highScore

        val accuracy = if (currentState.totalResponses > 0) currentState.correctResponses.toFloat() / currentState.totalResponses else 0f
        val rating = when {
            finalScore >= 10000 && accuracy > 0.85 -> Rating.PERFECT
            finalScore >= 6000 && accuracy > 0.75 -> Rating.GREAT
            finalScore >= 3000 && accuracy > 0.65 -> Rating.GOOD
            finalScore >= 1000 -> Rating.OK
            finalScore >= 300 -> Rating.POOR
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
            val newPlayCount = statsRepo.incrementPlayCount("fakeout")
            if (isNewHighScore) {
                statsRepo.setHighScore("fakeout", finalScore)
            }
            statsRepo.addToTotalScore("fakeout", finalScore)
            statsRepo.setBestRating("fakeout", rating)

            state.update { it.copy(
                phase = FakeoutPhase.ROUND_END,
                score = finalScore,
                highScore = if (isNewHighScore) finalScore else it.highScore,
                playCount = newPlayCount
            )}
        }
    }
}