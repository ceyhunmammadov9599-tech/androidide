package com.androidide.di

import com.androidide.core.agent.AgentEngine
import com.androidide.data.ai.GeminiRepository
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
    fun provideGeminiRepository(): GeminiRepository = GeminiRepository()

    @Provides
    @Singleton
    fun provideAgentEngine(gemini: GeminiRepository): AgentEngine = AgentEngine(gemini)
}
