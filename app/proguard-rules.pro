# VidLingo release keep rules.
# 注意：规则是为反射/ native 边界服务，不做全局 -keep class com.vidlingo.**，
# 否则 minify/shrink 失去意义。

# ---------------- 通用属性 ----------------
-keepattributes Signature, Exceptions, InnerClasses, EnclosingMethod, AnnotationDefault, *Annotation*
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn kotlinx.coroutines.**
-dontwarn kotlinx.coroutines.flow.**
-dontwarn org.jetbrains.annotations.**

# ---------------- JNI / whisper.cpp ----------------
# native 方法签名与宿主类名必须保持不变，否则 FindClass 找不到。
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.vidlingo.feature.asr.WhisperJni { *; }

# ---------------- Moonshine AAR（JNI 反射，release 必保） ----------------
# libmoonshine-jni.so 在 moonshineLoadTranscriberFromFiles 中按字符串名反射访问
# TranscriberOption.name 等字段（GetFieldID）。R8 一旦把字段名/类名改名，
# 真机 release 包必现 NoSuchFieldError: no field "name" in TranscriberOption。
# debug 包不 minify 所以 MuMu 测试从未暴露。必须整包 keep，不参与混淆/裁剪。
-keep class ai.moonshine.** { *; }
-keep class ai.moonshine.voice.** { *; }
-keepnames class ai.moonshine.** { *; }
-dontwarn ai.moonshine.**

# ---------------- Room ----------------
-keep class * extends androidx.room.RoomDatabase { <init>(...); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }
-keep class com.vidlingo.core.database.AppDatabase { *; }
-keep class com.vidlingo.core.database.AppDatabase_Impl { *; }
-dontwarn androidx.room.paging.**

# ---------------- Hilt / Dagger ----------------
-keep class com.vidlingo.app.VidLingoApplication { *; }
-keep class dagger.hilt.android.internal.managers.** { *; }
-keep class **_HiltModules { *; }
-keep class **_HiltModule { *; }
-keep class **_HiltComponents { *; }
-keep class **_HiltComponent { *; }
-keep class **_Factory { *; }
-keep class **_MembersInjector { *; }
-dontwarn dagger.hilt.android.internal.**

# ---------------- WorkManager（反射构造 Worker） ----------------
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class com.vidlingo.feature.**.*Worker { *; }
-dontwarn androidx.work.multiprocess.**

# ---------------- Media3 ----------------
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# ---------------- ML Kit（OCR pipeline 内部反射） ----------------
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_vision_text.**

# ---------------- Retrofit / DataStore ----------------
-keepclassmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-dontwarn androidx.datastore.**
