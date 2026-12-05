package com.gyan.agentx.core.di

import android.content.Context
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.local.EventLogStore
import com.gyan.agentx.data.local.PreferencesStore
import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.data.repository.EventLogRepositoryImpl
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.data.repository.SettingsRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt module wiring the Phase 1 data layer. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun providePreferencesStore(@ApplicationContext context: Context): PreferencesStore =
        PreferencesStore(context)

    @Provides
    @Singleton
    fun provideEventLogStore(@ApplicationContext context: Context): EventLogStore =
        EventLogStore(context)

    @Provides
    @Singleton
    fun provideSettingsRepository(store: PreferencesStore): SettingsRepository =
        SettingsRepositoryImpl(store)

    @Provides
    @Singleton
    fun provideEventLogRepository(store: EventLogStore): EventLogRepository =
        EventLogRepositoryImpl(store)

    @Provides
    @Singleton
    fun provideEventLogger(repository: EventLogRepository): EventLogger =
        EventLogger(repository)
}
