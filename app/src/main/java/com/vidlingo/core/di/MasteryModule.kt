package com.vidlingo.core.di

import com.vidlingo.core.mastery.DefaultUserMasteryProvider
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.feature.srs.SrsUserMasteryProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt 绑定替换记录：
 * 替换前（模块 4 单独交付时）：`provideUserMasteryProvider(): UserMasteryProvider = DefaultUserMasteryProvider()`
 * 替换后（模块 7 落地，当前）：返回 SrsUserMasteryProvider，模块 4 代码无需改动。
 */
@Module
@InstallIn(SingletonComponent::class)
object MasteryModule {
    @Provides
    @Singleton
    fun provideUserMasteryProvider(implementation: SrsUserMasteryProvider): UserMasteryProvider = implementation

    @Provides
    @Singleton
    fun provideDefaultUserMasteryProvider(): DefaultUserMasteryProvider = DefaultUserMasteryProvider()
}
