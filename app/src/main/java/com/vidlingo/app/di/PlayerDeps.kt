package com.vidlingo.app.di

import android.content.Context
import com.vidlingo.core.mastery.CefrLexicon
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** 用现有 Hilt 图提供播放页所需单例，避免新增 hilt-navigation-compose 依赖。 */
object PlayerDeps {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Entry {
        fun cefrLexicon(): CefrLexicon
        fun srsRepository(): SrsRepository
    }

    fun from(context: Context): Entry =
        EntryPointAccessors.fromApplication(context.applicationContext, Entry::class.java)
}
