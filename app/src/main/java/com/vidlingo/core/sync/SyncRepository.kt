package com.vidlingo.core.sync

import com.vidlingo.core.database.FolderDao
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.storage.XpManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import android.content.Context

@Singleton
class SyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val cardDao: ReviewCardDao,
    private val wordDao: WordEntryDao,
    private val folderDao: FolderDao,
    private val xpManager: XpManager,
    private val dispatchers: DispatcherProvider,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun exportPayload(): SyncPayload = withContext(dispatchers.io) {
        SyncPayload(
            updatedAt = System.currentTimeMillis(),
            folders = folderDao.observeAll().first(),
            cards = cardDao.all(),
            words = wordDao.all(),
            xp = xpManager.state.first(),
        )
    }

    suspend fun importPayload(payload: SyncPayload) = withContext(dispatchers.io) {
        payload.folders.forEach { folderDao.upsert(it) }
        cardDao.upsertAll(payload.cards)
        wordDao.insertAll(payload.words)
        xpManager.setState(payload.xp)
    }

    /** WebDAV：先拉远端，按 updatedAt/lastReviewAt 合并，再 PUT 覆盖。 */
    suspend fun webDavSync(): Result<SyncPayload> = withContext(dispatchers.io) {
        runCatching {
            val cfg = settings.webDavConfig.first()
            require(cfg.url.isNotBlank()) { "请先填写 WebDAV URL" }
            val url = cfg.url.trimEnd('/') + "/vidlingo_sync.json"
            val auth = Credentials.basic(cfg.username, cfg.password)

            val get = Request.Builder().url(url).header("Authorization", auth).get().build()
            val remoteJson = client.newCall(get).execute().use { response ->
                when {
                    response.isSuccessful -> response.body?.string().orEmpty()
                    response.code == 404 -> ""
                    else -> throw IllegalStateException("WebDAV 读取失败：${response.code}")
                }
            }
            val local = exportPayload()
            val merged = if (remoteJson.isBlank()) local else {
                SyncMerger.merge(local, SyncJson.decode(remoteJson))
            }
            importPayload(merged)
            val body = SyncJson.encode(merged).toRequestBody("application/json".toMediaType())
            val put = Request.Builder().url(url).header("Authorization", auth).put(body).build()
            client.newCall(put).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("WebDAV 上传失败：${response.code}")
            }
            merged
        }
    }

    /** 扫码配对后由对方 URL 拉取一次并合并（只传 JSON）。 */
    suspend fun mergeFromUrl(url: String): Result<SyncPayload> = withContext(dispatchers.io) {
        runCatching {
            val request = Request.Builder().url(url).get().build()
            val remoteJson = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("配对失败：${response.code}")
                response.body?.string().orEmpty()
            }
            require(remoteJson.isNotBlank()) { "配对失败：空数据" }
            val merged = SyncMerger.merge(exportPayload(), SyncJson.decode(remoteJson))
            importPayload(merged)
            merged
        }
    }

    fun localIpAddress(): String {
        val interfaces = java.net.NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
        return interfaces.toList().flatMap { nic ->
            nic.inetAddresses.toList()
        }.firstOrNull { address ->
            address is java.net.Inet4Address && !address.isLoopbackAddress && address.isSiteLocalAddress
        }?.hostAddress ?: "127.0.0.1"
    }
}
