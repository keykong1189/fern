package com.vidlingo.feature.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.vidlingo.core.streaming.StreamingCache
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** v2.5：ExoPlayer 实例管理从 UI 状态中解耦，单独持有并暴露 PlayerController。 */
@Singleton
class ExoPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val streamingCache: StreamingCache,
) : PlayerController {
    private var instance: ExoPlayer? = null
    override val player: Player? get() = instance

    /** ViewModel 创建带业务监听的 player 后交给控制器持有，UI 状态不再直接保存实例。 */
    fun attach(player: ExoPlayer) {
        if (instance === player) return
        // 旧实例先 stop 再 release，避免切换视频时残留音频。
        instance?.let { old ->
            old.stop()
            old.release()
        }
        instance = player
    }

    fun ensure(): ExoPlayer = instance ?: ExoPlayer.Builder(context.applicationContext)
        // content:// → ContentDataSource；http(s) → 缓存 + OkHttp。
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                DefaultDataSource.Factory(context.applicationContext, streamingCache.cacheDataSourceFactory)
            )
        )
        .build().also { instance = it }

    override fun prepare(uri: android.net.Uri, startPositionMs: Long, speed: Float) {
        val p = ensure()
        p.setMediaItem(MediaItem.fromUri(uri))
        p.playbackParameters = PlaybackParameters(speed, 1f)
        p.prepare()
        p.seekTo(startPositionMs.coerceAtLeast(0))
        p.playWhenReady = true
    }

    override fun playPause() {
        val p = instance ?: return
        if (p.isPlaying) {
            p.pause()
            return
        }
        if (PlaybackControlPolicy.shouldRestart(p.playbackState, p.currentPosition, p.duration)) {
            p.seekTo(0L)
        }
        p.play()
    }

    override fun seekBy(deltaMs: Long) {
        instance?.let { it.seekTo((it.currentPosition + deltaMs).coerceAtLeast(0)) }
    }

    override fun seekTo(positionMs: Long) {
        instance?.seekTo(positionMs.coerceAtLeast(0))
    }

    override fun setSpeed(speed: Float) {
        instance?.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 4f), 1f)
    }

    override fun release() {
        instance?.let { player ->
            // release() 本身会停，但显式 stop 保证「返回首页即静音」不依赖解码器释放时机。
            player.stop()
            player.release()
        }
        instance = null
    }
}
