package com.vidlingo.feature.player

/**
 * 播放生命周期的最小动作集合。抽成接口后，状态迁移可在 JVM 单测中验证，
 * 不依赖 Android Player / Context。
 */
interface PlaybackLifecycleActions {
    val isPlaying: Boolean
    fun pause()
    fun resume()
    fun savePosition()
    fun stopAndRelease()
}

/**
 * 统一管理「后台 / 回前台 / 离开播放页 / 当前视频被删除」四种播放状态迁移。
 *
 * PlayerViewModel 是 Activity 作用域，仅靠 onCleared() 释放太晚：
 * 返回首页或删除视频后播放器会继续出声。这里在离开页面的第一时间落库进度并释放 Player。
 */
class PlaybackLifecycleTracker(private val actions: PlaybackLifecycleActions) {
    private var resumeOnStart = false
    private var released = false

    /** 每次 prepare 新视频时重置，避免上一次退出留下的状态影响新播放。 */
    fun onNewPlayback() {
        resumeOnStart = false
        released = false
    }

    fun onHostStop() {
        if (released) return
        resumeOnStart = actions.isPlaying
        if (resumeOnStart) actions.pause()
        actions.savePosition()
    }

    fun onHostStart() {
        if (released || !resumeOnStart) return
        resumeOnStart = false
        actions.resume()
    }

    /**
     * 离开播放页：先记位置，再停止并释放；重复调用不会重复落库。
     * [mediaId] 用于丢弃转场竞态——旧页面 dispose 时若已经切到新视频，不能再释放新 Player。
     */
    fun onExit(mediaId: String? = null, currentMediaId: String? = null) {
        if (released) return
        if (mediaId != null && mediaId != currentMediaId) return
        released = true
        resumeOnStart = false
        actions.savePosition()
        actions.stopAndRelease()
    }

    /** 删除媒体时只处理当前正在播放的条目。 */
    fun onMediaRemoved(mediaId: String, currentMediaId: String?) {
        if (mediaId == currentMediaId) onExit()
    }
}
