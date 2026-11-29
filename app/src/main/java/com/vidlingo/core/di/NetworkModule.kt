package com.vidlingo.core.di

import com.vidlingo.app.BuildConfig
import com.vidlingo.core.network.AuthInterceptor
import com.vidlingo.core.network.RedactingLogger
import com.vidlingo.core.network.RetryInterceptor
import com.vidlingo.core.storage.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    fun buildOkHttpClient(
        apiKeyProvider: () -> String,
        enableLogging: Boolean,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor(apiKeyProvider))
        .addInterceptor(RetryInterceptor())
        .apply { if (enableLogging) addInterceptor(RedactingLogger()) }
        .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(settings: SettingsRepository): OkHttpClient =
        buildOkHttpClient(settings::apiKeyBlocking, BuildConfig.DEBUG)
}
