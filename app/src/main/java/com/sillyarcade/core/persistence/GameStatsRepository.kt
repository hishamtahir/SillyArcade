package com.sillyarcade.core.persistence

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesKeys
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesDataStore
import androidx.datastore.preferences.rxjava3.preferencesDataStore
import androidx.datastore.rxjava3.RxDataStore
import androidx.datastore.rxjava3.RxDataStoreBuilder
import com.sillyarcade.core.architecture.Rating
import io.reactivex.rxjava3.core.Flowable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

private object Keys {
    val HIGH_SCORE_PREFIX = PreferencesKeys.int("high_score_")
    val PLAY_COUNT_PREFIX = PreferencesKeys.int("play_count_")
    val TOTAL_SCORE_PREFIX = PreferencesKeys.long("total_score_")
    val BEST_RATING_PREFIX = PreferencesKeys.int("best_rating_")
    val MUTE_AUDIO = PreferencesKeys.boolean("mute_audio")
    val MUTE_HAPTICS = PreferencesKeys.boolean("mute_haptics")
    val DARK_THEME = PreferencesKeys.boolean("dark_theme")
    val TOTAL_PLAY_TIME = PreferencesKeys.long("total_play_time")
    val GAMES_UNLOCKED = PreferencesKeys.int("games_unlocked")
}

class GameStatsRepository(private val context: Context) {
    private val dataStore = context.preferencesDataStore("silly_arcade_prefs")
    private val rxDataStore: RxDataStore<Preferences> = RxDataStoreBuilder(context, "silly_arcade_prefs").build()

    suspend fun getHighScore(gameId: String): Int {
        val prefs = dataStore.data.first()
        return prefs[Keys.HIGH_SCORE_PREFIX(gameId)] ?: 0
    }

    suspend fun setHighScore(gameId: String, score: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.HIGH_SCORE_PREFIX(gameId)] = score
        }
    }

    suspend fun getPlayCount(gameId: String): Int {
        val prefs = dataStore.data.first()
        return prefs[Keys.PLAY_COUNT_PREFIX(gameId)] ?: 0
    }

    suspend fun incrementPlayCount(gameId: String): Int {
        val prefs = dataStore.data.first()
        val current = prefs[Keys.PLAY_COUNT_PREFIX(gameId)] ?: 0
        val newCount = current + 1
        dataStore.edit { prefs ->
            prefs[Keys.PLAY_COUNT_PREFIX(gameId)] = newCount
        }
        return newCount
    }

    suspend fun getTotalScore(gameId: String): Long {
        val prefs = dataStore.data.first()
        return prefs[Keys.TOTAL_SCORE_PREFIX(gameId)] ?: 0L
    }

    suspend fun addToTotalScore(gameId: String, score: Int) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_SCORE_PREFIX(gameId)] ?: 0L
            prefs[Keys.TOTAL_SCORE_PREFIX(gameId)] = current + score
        }
    }

    suspend fun getBestRating(gameId: String): Rating {
        val prefs = dataStore.data.first()
        val ordinal = prefs[Keys.BEST_RATING_PREFIX(gameId)] ?: Rating.DISASTER.ordinal
        return Rating.values()[ordinal.coerceIn(0, Rating.values().lastIndex)]
    }

    suspend fun setBestRating(gameId: String, rating: Rating) {
        dataStore.edit { prefs ->
            val currentOrdinal = prefs[Keys.BEST_RATING_PREFIX(gameId)] ?: Rating.DISASTER.ordinal
            if (rating.ordinal < currentOrdinal) {
                prefs[Keys.BEST_RATING_PREFIX(gameId)] = rating.ordinal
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

    fun observeHighScore(gameId: String): kotlinx.coroutines.flow.StateFlow<Int> {
        return rxDataStore.data
            .map { prefs -> prefs[Keys.HIGH_SCORE_PREFIX(gameId)] ?: 0 }
            .toFlow()
            .stateIn(
                scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
                started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(),
                initialValue = 0
            )
    }

    fun observeMuteAudio(): kotlinx.coroutines.flow.StateFlow<Boolean> {
        return rxDataStore.data
            .map { prefs -> prefs[Keys.MUTE_AUDIO] ?: false }
            .toFlow()
            .stateIn(
                scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
                started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(),
                initialValue = false
            )
    }

    fun observeMuteHaptics(): kotlinx.coroutines.flow.StateFlow<Boolean> {
        return rxDataStore.data
            .map { prefs -> prefs[Keys.MUTE_HAPTICS] ?: false }
            .toFlow()
            .stateIn(
                scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
                started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(),
                initialValue = false
            )
    }

    fun observeDarkTheme(): kotlinx.coroutines.flow.StateFlow<Boolean> {
        return rxDataStore.data
            .map { prefs -> prefs[Keys.DARK_THEME] ?: true }
            .toFlow()
            .stateIn(
                scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
                started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(),
                initialValue = true
            )
    }
}

private fun <T> io.reactivex.rxjava3.core.Flowable<T>.toFlow(): kotlinx.coroutines.flow.Flow<T> = kotlinx.coroutines.flow.channelFlow {
    val subscription = subscribe(
        { send(it) },
        { throw it },
        { close() }
    )
    awaitClose { subscription.dispose() }
}