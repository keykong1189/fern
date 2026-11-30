import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// v3.0.0：默认 release 仅 arm64-v8a（含 ARM 平板/折叠屏）。
// x86_64 仅用于模拟器联调，显式传 -PincludeEmulatorAbi=true 才会编入。
val includeEmulatorAbi = providers.gradleProperty("includeEmulatorAbi")
    .map { it.toBoolean() }
    .getOrElse(false)
val releaseAbis = if (includeEmulatorAbi) listOf("arm64-v8a", "x86_64") else listOf("arm64-v8a")

// Release 签名只从环境变量或本地 local.properties 读取；仓库内不保存任何密钥/密码。
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty(prop)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("SIGNING_STORE_FILE", "signing.storeFile")
val releaseKeyAlias = signingValue("SIGNING_KEY_ALIAS", "signing.keyAlias")
val releaseStorePassword = signingValue("SIGNING_STORE_PASSWORD", "signing.storePassword")
    ?: System.getenv("SIGNING_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("signing.password")?.takeIf { it.isNotBlank() }
val releaseKeyPassword = signingValue("SIGNING_KEY_PASSWORD", "signing.keyPassword")
    ?: System.getenv("SIGNING_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("signing.password")?.takeIf { it.isNotBlank() }
val releaseSigningReady = listOf(
    releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword
).all { !it.isNullOrBlank() }
if (!releaseSigningReady) {
    logger.lifecycle(
        "Release signing is not configured. Set SIGNING_* env vars or copy " +
            "local.properties.example to local.properties; assembleRelease will produce an unsigned APK."
    )
}

android {
    namespace = "com.vidlingo.app"
    compileSdk = 34
    ndkVersion = "26.3.11579264"

    // 仅在本机配置了签名材料时才创建 release signingConfig。
    signingConfigs {
        create("release") {
            if (releaseSigningReady) {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    defaultConfig {
        applicationId = "com.vidlingo.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 30
        versionName = "3.5.7"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                abiFilters += releaseAbis
            }
        }
    }

    // v3.0.0：AAR 自带的 native 库按 ABI 过滤；任何情况下都不打 32 位库。
    packaging {
        jniLibs {
            excludes += buildList {
                add("**/x86/*.so")
                add("**/armeabi-v7a/*.so")
                if (!includeEmulatorAbi) add("**/x86_64/*.so")
            }
        }
    }

    buildTypes {
        getByName("release") {
            if (releaseSigningReady) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons.core)
    implementation(libs.androidx.compose.icons.extended)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.okhttp)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.retrofit)
    implementation(libs.androidx.security.crypto)
    // v1.1 模块 11：硬字幕 OCR（拉丁 + 中文模型）。
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.text.recognition.chinese)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    // 仅 JVM 单测使用真实 org.json；运行时仍用 Android framework 实现，不进 APK
    testImplementation(libs.json.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.hilt.android)
    androidTestAnnotationProcessor(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
