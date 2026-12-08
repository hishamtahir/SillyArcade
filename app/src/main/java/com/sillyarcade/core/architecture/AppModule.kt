package com.sillyarcade.core.architecture

import android.content.Context
import com.sillyarcade.core.audio.SoundManager
import com.sillyarcade.core.haptics.HapticsManager
import com.sillyarcade.core.persistence.GameStatsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideSoundManager(@dagger.hilt.android.qualifiers.ApplicationContext context: Context): SoundManager {
        return SoundManager(context)
    }

    @Provides
    @Singleton
    fun provideHapticsManager(@dagger.hilt.android.qualifiers.ApplicationContext context: Context): HapticsManager {
        return HapticsManager(context)
    }

    @Provides
    @Singleton
    fun provideGameStatsRepository(@dagger.hilt.android.qualifiers.ApplicationContext context: Context): GameStatsRepository {
        return GameStatsRepository(context)
    }
}