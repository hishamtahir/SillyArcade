package com.sillyarcade.core.architecture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

abstract class BaseViewModel : ViewModel() {
    protected val viewModelJob = SupervisorJob()
    protected val viewModelScope: CoroutineScope
        get() = super.viewModelScope + viewModelJob

    override fun onCleared() {
        viewModelJob.cancel()
        super.onCleared()
    }
}

interface GameViewModel<T : GameState> : BaseViewModel {
    val state: androidx.lifecycle.MutableStateFlow<T>
    fun onEvent(event: GameEvent)
    fun restart()
}

sealed interface GameEvent {
    data class Tap(val x: Float, val y: Float) : GameEvent
    data class LongPress(val x: Float, val y: Float) : GameEvent
    object Start : GameEvent
    object Restart : GameEvent
    object Pause : GameEvent
    object Resume : GameEvent
    data class TimerTick(val elapsedMs: Long) : GameEvent
    data class PhysicsStep(val dt: Float) : GameEvent
}

sealed interface GameState {
    data class Idle(val highScore: Int, val playCount: Int) : GameState
    data class Countdown(val secondsRemaining: Int, val highScore: Int) : GameState
    data class Playing(val score: Int, val timeRemainingMs: Long, val extra: Any?) : GameState
    data class Paused(val score: Int, val timeRemainingMs: Long) : GameState
    data class RoundEnd(val score: Int, val rating: Rating, val isNewHighScore: Boolean, val highScore: Int) : GameState
}

enum class Rating {
    PERFECT, GREAT, GOOD, OK, POOR, DISASTER
}

fun Rating.label(): String = when (this) {
    Rating.PERFECT -> "PERFECT! ✨"
    Rating.GREAT -> "GREAT! 🌟"
    Rating.GOOD -> "GOOD! 👍"
    Rating.OK -> "OK 👌"
    Rating.POOR -> "MEH 😐"
    Rating.DISASTER -> "DISASTER 💥"
}

fun Rating.color(): androidx.compose.ui.graphics.Color = when (this) {
    Rating.PERFECT -> androidx.compose.ui.graphics.Color(0xFF00E676)
    Rating.GREAT -> androidx.compose.ui.graphics.Color(0xFF64DD17)
    Rating.GOOD -> androidx.compose.ui.graphics.Color(0xFFFFFF00)
    Rating.OK -> androidx.compose.ui.graphics.Color(0xFFFFD600)
    Rating.POOR -> androidx.compose.ui.graphics.Color(0xFFFFAB00)
    Rating.DISASTER -> androidx.compose.ui.graphics.Color(0xFFFF1744)
}