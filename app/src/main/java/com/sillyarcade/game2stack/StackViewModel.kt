package com.sillyarcade.game2stack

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
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.max

data class StackBlock(
    val id: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float,
    val vx: Float,
    val vy: Float,
    val vr: Float,
    val color: Int,
    val isPlaced: Boolean = false,
    val isCurrent: Boolean = false
) {
    fun copy(
        x: Float = this.x,
        y: Float = this.y,
        rotation: Float = this.rotation,
        vx: Float = this.vx,
        vy: Float = this.vy,
        vr: Float = this.vr,
        isPlaced: Boolean = this.isPlaced,
        isCurrent: Boolean = this.isCurrent
    ) = StackBlock(id, x, y, width, height, rotation, vx, vy, vr, color, isPlaced, isCurrent)
}

data class StackState(
    val phase: StackPhase = StackPhase.IDLE,
    val blocks: List<StackBlock> = emptyList(),
    val currentBlock: StackBlock? = null,
    val baseX: Float = 0f,
    val baseY: Float = 0f,
    val baseWidth: Float = 200f,
    val baseHeight: Float = 30f,
    val baseRotation: Float = 0f,
    val baseVr: Float = 0f,
    val score: Int = 0,
    val perfectStacks: Int = 0,
    val combo: Int = 0,
    val highScore: Int = 0,
    val playCount: Int = 0,
    val screenWidth: Float = 0f,
    val screenHeight: Float = 0f
) : GameState {
    override fun toString(): String = "StackState(phase=$phase, score=$score, blocks=${blocks.size})"
}

enum class StackPhase {
    IDLE, PLAYING, COLLAPSING, ROUND_END
}

@dagger.hilt.android.lifecycle.HiltViewModel
class StackViewModel @Inject constructor(
    private val statsRepo: GameStatsRepository,
    private val soundManager: SoundManager,
    private val hapticsManager: HapticsManager
) : BaseViewModel(), com.sillyarcade.core.architecture.GameViewModel<StackState> {

    override val state = MutableStateFlow(StackState())

    private var gameLoopJob: kotlinx.coroutines.Job? = null
    private val random = java.util.Random()
    private val BLOCK_COLORS = listOf(
        0xFF00F5FF.toInt(), 0xFF00E676.toInt(), 0xFFFFFF00.toInt(), 0xFFFF9F00.toInt(),
        0xFFFF1744.toInt(), 0xFFBC13FE.toInt(), 0xFFFF006E.toInt()
    )
    private var blockIdCounter = 0

    init {
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("stack")
            val playCount = statsRepo.getPlayCount("stack")
            state.update { it.copy(highScore = highScore, playCount = playCount) }
        }
    }

    override fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.Start -> startGame()
            is GameEvent.Restart -> restart()
            is GameEvent.Tap -> handleTap()
            is GameEvent.PhysicsStep -> physicsStep(event.dt)
            else -> {}
        }
    }

    override fun restart() {
        gameLoopJob?.cancel()
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore("stack")
            val playCount = statsRepo.getPlayCount("stack")
            state.update { it.copy(
                phase = StackPhase.IDLE,
                blocks = emptyList(),
                currentBlock = null,
                baseRotation = 0f,
                baseVr = 0f,
                score = 0,
                perfectStacks = 0,
                combo = 0,
                highScore = highScore,
                playCount = playCount
            )}
        }
    }

    private fun startGame() {
        val currentState = state.value
        if (currentState.phase != StackPhase.IDLE) return
        if (currentState.screenWidth == 0f) return

        blockIdCounter = 0
        val baseWidth = min(currentState.screenWidth * 0.8f, 300f)
        val baseX = currentState.screenWidth / 2f
        val baseY = currentState.screenHeight * 0.85f

        val firstBlock = createBlock(baseX, baseY - 100f, baseWidth * 0.9f)

        state.update { it.copy(
            phase = StackPhase.PLAYING,
            baseX = baseX,
            baseY = baseY,
            baseWidth = baseWidth,
            baseHeight = 30f,
            currentBlock = firstBlock
        )}

        startGameLoop()
    }

    private fun createBlock(x: Float, y: Float, width: Float): StackBlock {
        val color = BLOCK_COLORS[random.nextInt(BLOCK_COLORS.size)]
        val height = 35f + random.nextFloat() * 20f
        val blockWidth = width * (0.7f + random.nextFloat() * 0.25f)
        return StackBlock(
            id = blockIdCounter++,
            x = x,
            y = y,
            width = blockWidth,
            height = height,
            rotation = 0f,
            vx = (random.nextFloat() - 0.5f) * 300f,
            vy = 0f,
            vr = 0f,
            color = color,
            isCurrent = true
        )
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastTime = System.nanoTime()
            while (state.value.phase == StackPhase.PLAYING) {
                val now = System.nanoTime()
                val dt = (now - lastTime) / 1_000_000_000.0f
                lastTime = now
                viewModelScope.launch { onEvent(GameEvent.PhysicsStep(dt)) }
                delay(16)
            }
        }
    }

    private fun physicsStep(dt: Float) {
        val currentState = state.value
        if (currentState.phase != StackPhase.PLAYING) return

        var newBlocks = currentState.blocks.toMutableList()
        var baseRotation = currentState.baseRotation
        var baseVr = currentState.baseVr
        var currentBlock = currentState.currentBlock
        var collapsed = false

        // Apply gravity and physics to placed blocks
        for (i in newBlocks.indices) {
            val block = newBlocks[i]
            if (block.isPlaced) {
                var newVy = block.vy + 2000f * dt
                var newY = block.y + newVy * dt
                var newVx = block.vx * 0.99f
                var newX = block.x + newVx * dt
                var newVr = block.vr * 0.98f
                var newRotation = block.rotation + newVr * dt

                // Check if block falls off screen
                if (newY > currentState.screenHeight + 200f) {
                    collapsed = true
                }

                newBlocks[i] = block.copy(
                    x = newX, y = newY, vx = newVx, vy = newVy, vr = newVr, rotation = newRotation
                )
            }
        }

        // Update base wobble
        val totalWeight = newBlocks.filter { it.isPlaced }.sumOf { (it.width * it.height).toDouble() }.toFloat()
        val torque = newBlocks.filter { it.isPlaced }.sumOf { ((it.x - currentState.baseX) * it.width * it.height).toDouble() }.toFloat()
        val targetRotation = (torque / max(1f, totalWeight)) * 0.001f
        baseVr += (targetRotation - baseRotation) * 3f * dt - baseVr * 2f * dt
        baseRotation += baseVr * dt
        baseRotation = baseRotation.coerceIn(-0.5f, 0.5f)

        // Update current falling block
        currentBlock?.let { block ->
            var newVy = block.vy + 1500f * dt
            var newY = block.y + newVy * dt
            var newVx = block.vx * 0.995f
            var newX = block.x + newVx * dt
            var newVr = block.vr * 0.99f
            var newRotation = block.rotation + newVr * dt

            // Check collision with stack
            val supportY = findSupportY(newBlocks, newX, block.width)
            if (newY + block.height / 2 >= supportY) {
                newY = supportY - block.height / 2
                newVy = 0f
                val offset = newX - currentState.baseX
                val alignment = 1f - abs(offset) / (currentState.baseWidth / 2f)
                val isPerfect = alignment > 0.9f

                if (isPerfect) {
                    soundManager.play(SoundId.PERFECT)
                    hapticsManager.trigger(HapticPattern.PERFECT)
                } else {
                    soundManager.play(SoundId.SUCCESS)
                    hapticsManager.trigger(HapticPattern.SUCCESS)
                }

                // Add to placed blocks
                val placedBlock = block.copy(
                    x = newX, y = newY, vx = 0f, vy = 0f, vr = 0f, rotation = 0f,
                    isPlaced = true, isCurrent = false
                )
                newBlocks.add(placedBlock)

                // Calculate score
                var newScore = currentState.score + 100
                var newPerfectStacks = currentState.perfectStacks
                var newCombo = currentState.combo + 1
                if (isPerfect) {
                    newScore += 200 + newCombo * 50
                    newPerfectStacks++
                } else {
                    newCombo = 0
                }

                // Spawn next block
                val nextWidth = min(block.width * 0.95f, currentState.baseWidth * 0.9f)
                val nextBlock = createBlock(currentState.baseX, currentState.baseY - 400f, nextWidth)

                state.update { it.copy(
                    blocks = newBlocks,
                    currentBlock = nextBlock,
                    baseRotation = baseRotation,
                    baseVr = baseVr,
                    score = newScore,
                    perfectStacks = newPerfectStacks,
                    combo = newCombo
                )}
            } else {
                // Check if block falls off screen
                if (newY > currentState.screenHeight + 200f) {
                    collapsed = true
                } else {
                    state.update { it.copy(
                        currentBlock = block.copy(x = newX, y = newY, vx = newVx, vy = newVy, vr = newVr, rotation = newRotation),
                        baseRotation = baseRotation,
                        baseVr = baseVr,
                        blocks = newBlocks
                    )}
                }
            }
        }

        if (collapsed) {
            endGame()
        }
    }

    private fun findSupportY(blocks: List<StackBlock>, x: Float, width: Float): Float {
        var highestY = state.value.baseY - state.value.baseHeight / 2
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

    private fun handleTap() {
        val currentState = state.value
        if (currentState.phase != StackPhase.PLAYING) return

        currentState.currentBlock?.let { block ->
            // Give a little horizontal nudge toward center
            val dx = currentState.baseX - block.x
            val newBlock = block.copy(vx = dx * 2f + (block.vx * 0.5f))
            state.update { it.copy(currentBlock = newBlock) }
            soundManager.play(SoundId.TAP)
            hapticsManager.trigger(HapticPattern.LIGHT_TAP)
        }
    }

    private fun endGame() {
        val currentState = state.value
        val finalScore = currentState.score
        val isNewHighScore = finalScore > currentState.highScore

        val rating = when {
            finalScore >= 5000 -> Rating.PERFECT
            finalScore >= 3000 -> Rating.GREAT
            finalScore >= 1500 -> Rating.GOOD
            finalScore >= 500 -> Rating.OK
            finalScore >= 100 -> Rating.POOR
            else -> Rating.DISASTER
        }

        soundManager.play(when (rating) {
            Rating.PERFECT -> SoundId.PERFECT
            Rating.GREAT -> SoundId.GREAT
            Rating.GOOD -> SoundId.GOOD
            else -> SoundId.CRASH
        })
        hapticsManager.trigger(when (rating) {
            Rating.PERFECT -> HapticPattern.PERFECT
            Rating.GREAT, Rating.GOOD -> HapticPattern.SUCCESS
            else -> HapticPattern.CRASH
        })

        gameLoopJob?.cancel()

        state.update { it.copy(phase = StackPhase.COLLAPSING) }

        viewModelScope.launch {
            delay(500)
            val newPlayCount = statsRepo.incrementPlayCount("stack")
            if (isNewHighScore) {
                statsRepo.setHighScore("stack", finalScore)
            }
            statsRepo.addToTotalScore("stack", finalScore)
            statsRepo.setBestRating("stack", rating)

            state.update { it.copy(
                phase = StackPhase.ROUND_END,
                score = finalScore,
                highScore = if (isNewHighScore) finalScore else it.highScore,
                playCount = newPlayCount
            )}
        }
    }
}