package com.vidlingo.feature.player

import androidx.media3.common.Player

/**
 * v2.5：播放控制契约。UI 只依赖此接口，ExoPlayer 实例生命周期由实现方持有，
 * 便于替换播放器引擎或做无 UI 的自动化验收，避免 UI 直接触碰 ExoPlayer。
 */
interface PlayerController {
    val player: Player?
    fun prepare(uri: android.net.Uri, startPositionMs: Long, speed: Float = 1f)
    fun playPause()
    fun seekBy(deltaMs: Long)
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun release()
}
