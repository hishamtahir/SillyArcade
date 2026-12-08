package com.sillyarcade.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sillyarcade.core.architecture.BaseViewModel
import com.sillyarcade.core.persistence.GameStatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GameInfo(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: String,
    val color: Int,
    val highScore: Int = 0,
    val playCount: Int = 0,
    val isUnlocked: Boolean = true
)

@dagger.hilt.android.lifecycle.HiltViewModel
class HubViewModel @Inject constructor(
    private val statsRepo: GameStatsRepository
) : BaseViewModel() {

    private val _gameInfos = MutableStateFlow<List<GameInfo>>(emptyList())
    val gameInfos = _gameInfos

    private val _muteAudio = MutableStateFlow(false)
    val muteAudio = _muteAudio

    private val _muteHaptics = MutableStateFlow(false)
    val muteHaptics = _muteHaptics

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme = _darkTheme

    init {
        loadData()
        observeSettings()
    }

    private fun loadData() {
        viewModelScope.launch {
            val games = listOf(
                GameInfo("panic", "Panic Button", "Don't Blink!", "🎯", 0xFFFF006E.toInt()),
                GameInfo("stack", "Wobbly Stack", "Balance the Chaos", "🏗️", 0xFF00F5FF.toInt()),
                GameInfo("frenzy", "Tap Frenzy", "Fast Fingers Win", "⚡", 0xFFCCFF00.toInt()),
                GameInfo("stop", "Stop At Zero", "Perfect Timing", "🎯", 0xFFFF9F00.toInt()),
                GameInfo("fakeout", "Fakeout Reflex", "Trust Nothing", "🎭", 0xFFBC13FE.toInt())
            )

            val updatedGames = games.map { game ->
                val highScore = statsRepo.getHighScore(game.id)
                val playCount = statsRepo.getPlayCount(game.id)
                game.copy(highScore = highScore, playCount = playCount)
            }
            _gameInfos.value = updatedGames
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            statsRepo.observeMuteAudio().collect { _muteAudio.value = it }
            statsRepo.observeMuteHaptics().collect { _muteHaptics.value = it }
            statsRepo.observeDarkTheme().collect { _darkTheme.value = it }
        }
    }

    fun toggleMuteAudio() {
        val newValue = !_muteAudio.value
        _muteAudio.value = newValue
        viewModelScope.launch { statsRepo.setMuteAudio(newValue) }
    }

    fun toggleMuteHaptics() {
        val newValue = !_muteHaptics.value
        _muteHaptics.value = newValue
        viewModelScope.launch { statsRepo.setMuteHaptics(newValue) }
    }

    fun toggleDarkTheme() {
        val newValue = !_darkTheme.value
        _darkTheme.value = newValue
        viewModelScope.launch { statsRepo.setDarkTheme(newValue) }
    }

    fun refreshGameStats(gameId: String) {
        viewModelScope.launch {
            val highScore = statsRepo.getHighScore(gameId)
            val playCount = statsRepo.getPlayCount(gameId)
            _gameInfos.value = _gameInfos.value.map { game ->
                if (game.id == gameId) game.copy(highScore = highScore, playCount = playCount) else game
            }
        }
    }
}