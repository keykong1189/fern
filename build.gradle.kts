buildscript {
    // AGP 8.5.2 内置 R8 读不懂 Kotlin 2.3 元数据；settings.gradle.kts 的
    // pluginManagement 覆盖只作用于插件解析，必须同时放到项目 buildscript 才能覆盖 R8 任务。
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools:r8:8.13.25")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
