package com.gyan.agentx.core.di

import android.content.Context
import androidx.room.Room
import com.gyan.agentx.database.AgentDao
import com.gyan.agentx.database.AppDatabase
import com.gyan.agentx.database.ChatMessageDao
import com.gyan.agentx.data.repository.AgentRepositoryImpl
import com.gyan.agentx.data.repository.ChatMessageRepositoryImpl
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.domain.repository.ChatMessageRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt module wiring the Phase 2 Room database. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "agentx.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideAgentDao(database: AppDatabase): AgentDao = database.agentDao()

    @Provides
    fun provideChatMessageDao(database: AppDatabase): ChatMessageDao =
        database.chatMessageDao()

    @Provides
    @Singleton
    fun provideAgentRepository(dao: AgentDao): AgentRepository =
        AgentRepositoryImpl(dao)

    @Provides
    @Singleton
    fun provideChatMessageRepository(dao: ChatMessageDao): ChatMessageRepository =
        ChatMessageRepositoryImpl(dao)
}
