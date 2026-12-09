pluginManagement {
    // Kotlin 2.3 元数据需要比 AGP 8.5.2 内置版本更新的 R8，否则 Release 收紧时报 metadata 解析警告。
    buildscript {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath("com.android.tools:r8:8.13.25")
        }
    }
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "VidLingo"
include(":app")
include(":asr-lab")
include(":mt-lab")
include(":whisper-lab")
