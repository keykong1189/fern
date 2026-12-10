package com.vidlingo.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.model.BboxCodec
import com.vidlingo.core.model.ListeningMode
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.feature.subtitle.SubtitleFontSize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "vidlingo_settings")
private val Context.dictationDataStore: DataStore<Preferences> by preferencesDataStore(name = "vidlingo_dictation")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** v1.6 WebDAV 同步配置；密码也放 DataStore（本机私有，不进备份 JSON）。 */
data class WebDavConfig(
    val url: String = "",
    val username: String = "",
    val password: String = "",
)

data class LlmConfig(
    val apiKey: String,
    val baseUrl: String,
    val model: String,
) {
    /** UI/日志只允许展示脱敏形式：前 4 后 4，中间 ***。空 Key 显示未设置。 */
    val maskedApiKey: String get() = maskApiKey(apiKey)

    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "gpt-4o-mini"

        fun maskApiKey(key: String): String {
            if (key.isBlank()) return "未设置"
            if (key.length <= 8) return "****"
            return "${key.take(4)}***${key.takeLast(4)}"
        }
    }
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "vidlingo_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    val themeMode: Flow<ThemeMode> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            runCatching { ThemeMode.valueOf(prefs[THEME_MODE] ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM)
        }

    val baseUrl: Flow<String> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[BASE_URL]?.takeIf { url -> url.isNotBlank() } ?: LlmConfig.DEFAULT_BASE_URL }

    val model: Flow<String> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[MODEL]?.takeIf { name -> name.isNotBlank() } ?: LlmConfig.DEFAULT_MODEL }

    /** FSRS 目标保留率，0.8-0.95，默认 0.9。 */
    val desiredRetention: Flow<Float> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            (prefs[DESIRED_RETENTION] ?: DEFAULT_DESIRED_RETENTION)
                .coerceIn(RETENTION_MIN, RETENTION_MAX)
        }

    /** v1.8 触觉反馈开关，默认开。 */
    val hapticsEnabled: Flow<Boolean> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[HAPTICS_ENABLED] ?: true }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[HAPTICS_ENABLED] = enabled }
    }

    /**
     * v3.5 播放器首次引导是否已展示过。
     * 只在玩家第一次进入时浮出一次「点字幕可查词收藏」的指引，之后永久不再打扰。
     */
    val playerGuideShown: Flow<Boolean> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[PLAYER_GUIDE_SHOWN] ?: false }

    suspend fun setPlayerGuideShown(shown: Boolean) {
        context.settingsDataStore.edit { it[PLAYER_GUIDE_SHOWN] = shown }
    }

    /** v3.9：上次完成权限自检的 versionCode；新装/更新后为 0 或旧值。 */
    val lastPermissionCheckVersion: Flow<Int> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[PERMISSION_CHECK_VERSION] ?: 0 }

    suspend fun markPermissionChecked(versionCode: Int) {
        context.settingsDataStore.edit { it[PERMISSION_CHECK_VERSION] = versionCode }
    }

    /** v3.9：每个媒体仅在首次进入且无字幕时自动弹一次字幕来源选择。 */
    fun subtitleGuideShown(mediaId: String): Flow<Boolean> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[booleanPreferencesKey("$SUBTITLE_GUIDE_SHOWN_PREFIX$mediaId")] ?: false }

    suspend fun markSubtitleGuideShown(mediaId: String) {
        context.settingsDataStore.edit { it[booleanPreferencesKey("$SUBTITLE_GUIDE_SHOWN_PREFIX$mediaId")] = true }
    }

    /** v1.8 字幕字号，默认中。 */
    val subtitleFontSize: Flow<SubtitleFontSize> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            runCatching { SubtitleFontSize.valueOf(prefs[SUBTITLE_FONT_SIZE] ?: SubtitleFontSize.MEDIUM.name) }
                .getOrDefault(SubtitleFontSize.MEDIUM)
        }

    suspend fun setSubtitleFontSize(size: SubtitleFontSize) {
        context.settingsDataStore.edit { it[SUBTITLE_FONT_SIZE] = size.name }
    }

    /** v1.8 字幕背景遮罩透明度，0-0.6，默认 0.22。 */
    val subtitleMaskAlpha: Flow<Float> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { (it[SUBTITLE_MASK_ALPHA] ?: DEFAULT_MASK_ALPHA).coerceIn(0f, 0.6f) }

    suspend fun setSubtitleMaskAlpha(alpha: Float) {
        context.settingsDataStore.edit { it[SUBTITLE_MASK_ALPHA] = alpha.coerceIn(0f, 0.6f) }
    }

    /** v3.8.5：全局字幕延迟（毫秒），正数为字幕延后；范围 ±2s。 */
    val cueDelayMs: Flow<Long> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { (it[CUE_DELAY_MS] ?: 0L).coerceIn(CUE_DELAY_MIN_MS, CUE_DELAY_MAX_MS) }

    suspend fun setCueDelayMs(ms: Long) {
        context.settingsDataStore.edit {
            it[CUE_DELAY_MS] = ms.coerceIn(CUE_DELAY_MIN_MS, CUE_DELAY_MAX_MS)
        }
    }

    /** 用户当前 CEFR 水平，A1-C2，默认 B1；用于脚本高亮阈值。 */
    val userCefrLevel: Flow<CefrLevel> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            runCatching { CefrLevel.valueOf(prefs[USER_CEFR] ?: CefrLevel.B1.name) }
                .getOrDefault(CefrLevel.B1)
        }

    suspend fun setUserCefrLevel(level: CefrLevel) {
        context.settingsDataStore.edit { it[USER_CEFR] = level.name }
    }

    /** v2.5：用户授权的视频目录树 URI，供同名字幕自动匹配使用（SAF，不上云）。 */
    val mediaTreeUri: Flow<String?> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[MEDIA_TREE_URI] }

    suspend fun setMediaTreeUri(uri: String) {
        context.settingsDataStore.edit { it[MEDIA_TREE_URI] = uri }
    }

    suspend fun setDesiredRetention(value: Float) {
        context.settingsDataStore.edit {
            it[DESIRED_RETENTION] = value.coerceIn(RETENTION_MIN, RETENTION_MAX)
        }
    }

    /** 每个视频的硬字幕框选区域（整帧归一化坐标）。 */
    fun hardSubtitleBbox(mediaId: String): Flow<NormalizedBox?> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs -> BboxCodec.decode(prefs[stringPreferencesKey("${HARD_SUBTITLE_BBOX_PREFIX}$mediaId")]) }

    suspend fun setHardSubtitleBbox(mediaId: String, box: NormalizedBox?) {
        val key = stringPreferencesKey("${HARD_SUBTITLE_BBOX_PREFIX}$mediaId")
        context.settingsDataStore.edit { prefs ->
            if (box == null) prefs.remove(key) else prefs[key] = BboxCodec.encode(box)
        }
    }

    /** 每个视频记住三档模式偏好；key 带 mediaId，杀进程重开仍恢复上次模式。 */
    fun listeningMode(mediaId: String): Flow<ListeningMode> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            val stored = prefs[stringPreferencesKey("${LISTEN_MODE_PREFIX}$mediaId")]
            runCatching { ListeningMode.valueOf(stored ?: ListeningMode.INTENSIVE.name) }
                .getOrDefault(ListeningMode.INTENSIVE)
        }

    suspend fun setListeningMode(mediaId: String, mode: ListeningMode) {
        context.settingsDataStore.edit {
            it[stringPreferencesKey("${LISTEN_MODE_PREFIX}$mediaId")] = mode.name
        }
    }

    /** 按视频保存的 ASR 专名（原始逗号串）；解析上限由 AsrKeytermsPolicy 负责。 */
    fun asrKeytermsRaw(mediaId: String): Flow<String> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[stringPreferencesKey("$ASR_KEYTERMS_PREFIX$mediaId")].orEmpty() }

    suspend fun setAsrKeyterms(mediaId: String, terms: List<String>) {
        val key = stringPreferencesKey("$ASR_KEYTERMS_PREFIX$mediaId")
        val value = terms.joinToString(",") { it.trim() }.trim(',')
        context.settingsDataStore.edit { prefs ->
            if (value.isEmpty()) prefs.remove(key) else prefs[key] = value
        }
    }

    suspend fun asrKeytermsOnce(mediaId: String): String =
        context.settingsDataStore.data.first()[stringPreferencesKey("$ASR_KEYTERMS_PREFIX$mediaId")].orEmpty()

    suspend fun llmConfig(): LlmConfig {
        val prefs = context.settingsDataStore.data.first()
        return LlmConfig(
            apiKey = securePrefs.getString(API_KEY, "").orEmpty(),
            baseUrl = prefs[BASE_URL]?.takeIf { it.isNotBlank() } ?: LlmConfig.DEFAULT_BASE_URL,
            model = prefs[MODEL]?.takeIf { it.isNotBlank() } ?: LlmConfig.DEFAULT_MODEL,
        )
    }

    val webDavConfig: Flow<WebDavConfig> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            WebDavConfig(
                url = prefs[WEBDAV_URL].orEmpty(),
                username = prefs[WEBDAV_USER].orEmpty(),
                password = prefs[WEBDAV_PASSWORD].orEmpty(),
            )
        }

    suspend fun setWebDavConfig(config: WebDavConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[WEBDAV_URL] = config.url
            prefs[WEBDAV_USER] = config.username
            prefs[WEBDAV_PASSWORD] = config.password
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[THEME_MODE] = mode.name }
    }

    suspend fun setBaseUrl(url: String) {
        context.settingsDataStore.edit { it[BASE_URL] = url.trim() }
    }

    suspend fun setModel(name: String) {
        context.settingsDataStore.edit { it[MODEL] = name.trim() }
    }

    fun setApiKey(key: String) {
        securePrefs.edit().putString(API_KEY, key.trim()).apply()
    }

    /** 网络拦截器需要同步读取 Key；来源为 EncryptedSharedPreferences，不进 DataStore/日志。 */
    fun apiKeyBlocking(): String = securePrefs.getString(API_KEY, "").orEmpty()

    suspend fun dictationStreak(sentenceHash: String): Int =
        context.dictationDataStore.data.first()[intPreferencesKey("streak_$sentenceHash")] ?: 0

    suspend fun setDictationStreak(sentenceHash: String, value: Int) {
        context.dictationDataStore.edit { it[intPreferencesKey("streak_$sentenceHash")] = value }
    }

    private companion object {
        const val DEFAULT_DESIRED_RETENTION = 0.9f
        const val RETENTION_MIN = 0.8f
        const val RETENTION_MAX = 0.95f
        const val DEFAULT_MASK_ALPHA = 0.22f
        const val CUE_DELAY_MIN_MS = -2_000L
        const val CUE_DELAY_MAX_MS = 2_000L
        val CUE_DELAY_MS = longPreferencesKey("cue_delay_ms")
        const val LISTEN_MODE_PREFIX = "listen_mode_"
        const val HARD_SUBTITLE_BBOX_PREFIX = "hard_subtitle_bbox_"
        const val ASR_KEYTERMS_PREFIX = "asr_keyterms_"
        const val SUBTITLE_GUIDE_SHOWN_PREFIX = "subtitle_guide_shown_"
        const val API_KEY = "llm_api_key"
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BASE_URL = stringPreferencesKey("llm_base_url")
        val MODEL = stringPreferencesKey("llm_model")
        val DESIRED_RETENTION = floatPreferencesKey("fsrs_desired_retention")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PLAYER_GUIDE_SHOWN = booleanPreferencesKey("player_guide_shown")
        val PERMISSION_CHECK_VERSION = intPreferencesKey("permission_check_version")
        val SUBTITLE_FONT_SIZE = stringPreferencesKey("subtitle_font_size")
        val SUBTITLE_MASK_ALPHA = floatPreferencesKey("subtitle_mask_alpha")
        val USER_CEFR = stringPreferencesKey("user_cefr_level")
        val MEDIA_TREE_URI = stringPreferencesKey("media_tree_uri")
        val WEBDAV_URL = stringPreferencesKey("webdav_url")
        val WEBDAV_USER = stringPreferencesKey("webdav_user")
        val WEBDAV_PASSWORD = stringPreferencesKey("webdav_password")
    }
}
