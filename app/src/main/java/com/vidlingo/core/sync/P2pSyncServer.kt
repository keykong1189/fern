package com.vidlingo.core.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/** 局域网 P2P：只在本机暴露学习数据 JSON（GET 提供 / POST 合并），绝不传视频文件。 */
@Singleton
class P2pSyncServer @Inject constructor(
    private val repository: SyncRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: ServerSocket? = null

    val port = 8899

    fun start(): String {
        if (server != null) return url()
        server = ServerSocket(port).also { socket ->
            scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = try { socket.accept() } catch (_: Exception) { break }
                    launch { handle(client) }
                }
            }
        }
        return url()
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
    }

    fun url(): String = "http://${repository.localIpAddress()}:$port/sync.json"

    private suspend fun handle(client: java.net.Socket) {
        runCatching {
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))
            val requestLine = reader.readLine().orEmpty()
            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
                }
            }
            val isPost = requestLine.startsWith("POST")
            val body = if (contentLength > 0) {
                val buffer = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = reader.read(buffer, read, contentLength - read)
                    if (n < 0) break
                    read += n
                }
                String(buffer, 0, read)
            } else ""

            if (isPost && body.isNotBlank()) {
                val incoming = SyncJson.decode(body)
                val merged = SyncMerger.merge(repository.exportPayload(), incoming)
                repository.importPayload(merged)
            }
            val payload = SyncJson.encode(repository.exportPayload())
            val response = "HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: ${payload.toByteArray(StandardCharsets.UTF_8).size}\r\n" +
                "Connection: close\r\n\r\n$payload"
            client.getOutputStream().write(response.toByteArray(StandardCharsets.UTF_8))
            client.getOutputStream().flush()
        }
        runCatching { client.close() }
    }
}
