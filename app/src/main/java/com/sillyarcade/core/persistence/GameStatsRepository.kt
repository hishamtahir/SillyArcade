package com.sillyarcade.core.persistence

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.sillyarcade.core.architecture.Rating
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.sillyArcadeDataStore: DataStore<Preferences> by preferencesDataStore(name = "silly_arcade_prefs")

private object Keys {
    const val HIGH_SCORE_PREFIX = "high_score_"
    const val PLAY_COUNT_PREFIX = "play_count_"
    const val TOTAL_SCORE_PREFIX = "total_score_"
    const val BEST_RATING_PREFIX = "best_rating_"
    val MUTE_AUDIO = booleanPreferencesKey("mute_audio")
    val MUTE_HAPTICS = booleanPreferencesKey("mute_haptics")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val TOTAL_PLAY_TIME = longPreferencesKey("total_play_time")
    val GAMES_UNLOCKED = intPreferencesKey("games_unlocked")
}

class GameStatsRepository(private val context: Context) {
    private val dataStore = context.sillyArcadeDataStore

    suspend fun getHighScore(gameId: String): Int {
        val prefs = dataStore.data.first()
        return prefs[intPreferencesKey(Keys.HIGH_SCORE_PREFIX + gameId)] ?: 0
    }

    suspend fun setHighScore(gameId: String, score: Int) {
        dataStore.edit { prefs ->
            prefs[intPreferencesKey(Keys.HIGH_SCORE_PREFIX + gameId)] = score
        }
    }

    suspend fun getPlayCount(gameId: String): Int {
        val prefs = dataStore.data.first()
        return prefs[intPreferencesKey(Keys.PLAY_COUNT_PREFIX + gameId)] ?: 0
    }

    suspend fun incrementPlayCount(gameId: String): Int {
        val prefs = dataStore.data.first()
        val current = prefs[intPreferencesKey(Keys.PLAY_COUNT_PREFIX + gameId)] ?: 0
        val newCount = current + 1
        dataStore.edit { prefs ->
            prefs[intPreferencesKey(Keys.PLAY_COUNT_PREFIX + gameId)] = newCount
        }
        return newCount
    }

    suspend fun getTotalScore(gameId: String): Long {
        val prefs = dataStore.data.first()
        return prefs[longPreferencesKey(Keys.TOTAL_SCORE_PREFIX + gameId)] ?: 0L
    }

    suspend fun addToTotalScore(gameId: String, score: Int) {
        dataStore.edit { prefs ->
            val current = prefs[longPreferencesKey(Keys.TOTAL_SCORE_PREFIX + gameId)] ?: 0L
            prefs[longPreferencesKey(Keys.TOTAL_SCORE_PREFIX + gameId)] = current + score
        }
    }

    suspend fun getBestRating(gameId: String): Rating {
        val prefs = dataStore.data.first()
        val ordinal = prefs[intPreferencesKey(Keys.BEST_RATING_PREFIX + gameId)] ?: Rating.DISASTER.ordinal
        return Rating.values()[ordinal.coerceIn(0, Rating.values().lastIndex)]
    }

    suspend fun setBestRating(gameId: String, rating: Rating) {
        dataStore.edit { prefs ->
            val currentOrdinal = prefs[intPreferencesKey(Keys.BEST_RATING_PREFIX + gameId)] ?: Rating.DISASTER.ordinal
            if (rating.ordinal < currentOrdinal) {
                prefs[intPreferencesKey(Keys.BEST_RATING_PREFIX + gameId)] = rating.ordinal
            }
        }
    }

    suspend fun getMuteAudio(): Boolean {
        val prefs = dataStore.data.first()
        return prefs[Keys.MUTE_AUDIO] ?: false
    }

    suspend fun setMuteAudio(muted: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MUTE_AUDIO] = muted
        }
    }

    suspend fun getMuteHaptics(): Boolean {
        val prefs = dataStore.data.first()
        return prefs[Keys.MUTE_HAPTICS] ?: false
    }

    suspend fun setMuteHaptics(muted: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MUTE_HAPTICS] = muted
        }
    }

    suspend fun getDarkTheme(): Boolean {
        val prefs = dataStore.data.first()
        return prefs[Keys.DARK_THEME] ?: true
    }

    suspend fun setDarkTheme(dark: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = dark
        }
    }

    suspend fun getTotalPlayTime(): Long {
        val prefs = dataStore.data.first()
        return prefs[Keys.TOTAL_PLAY_TIME] ?: 0L
    }

    suspend fun addPlayTime(ms: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_PLAY_TIME] ?: 0L
            prefs[Keys.TOTAL_PLAY_TIME] = current + ms
        }
    }

    suspend fun getGamesUnlocked(): Int {
        val prefs = dataStore.data.first()
        return prefs[Keys.GAMES_UNLOCKED] ?: 1
    }

    suspend fun setGamesUnlocked(count: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.GAMES_UNLOCKED] = count
        }
    }

    fun observeHighScore(gameId: String): StateFlow<Int> {
        return dataStore.data
            .map { prefs -> prefs[intPreferencesKey(Keys.HIGH_SCORE_PREFIX + gameId)] ?: 0 }
            .stateIn(
                scope = CoroutineScope(Dispatchers.Main),
                started = SharingStarted.WhileSubscribed(),
                initialValue = 0
            )
    }

    fun observeMuteAudio(): StateFlow<Boolean> {
        return dataStore.data
            .map { prefs -> prefs[Keys.MUTE_AUDIO] ?: false }
            .stateIn(
                scope = CoroutineScope(Dispatchers.Main),
                started = SharingStarted.WhileSubscribed(),
                initialValue = false
            )
    }

    fun observeMuteHaptics(): StateFlow<Boolean> {
        return dataStore.data
            .map { prefs -> prefs[Keys.MUTE_HAPTICS] ?: false }
            .stateIn(
                scope = CoroutineScope(Dispatchers.Main),
                started = SharingStarted.WhileSubscribed(),
                initialValue = false
            )
    }

    fun observeDarkTheme(): StateFlow<Boolean> {
        return dataStore.data
            .map { prefs -> prefs[Keys.DARK_THEME] ?: true }
            .stateIn(
                scope = CoroutineScope(Dispatchers.Main),
                started = SharingStarted.WhileSubscribed(),
                initialValue = true
            )
    }
}
