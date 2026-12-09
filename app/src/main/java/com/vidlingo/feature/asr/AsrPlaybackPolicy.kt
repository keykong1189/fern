package com.vidlingo.feature.asr

/** ASR 长任务与播放器的交互策略。纯逻辑，便于单测锁定 UI 行为。 */
object AsrPlaybackPolicy {
    /** 生成字幕期间暂停播放：解码与识别都会和视频播放争抢 CPU/IO。 */
    fun shouldPauseOnAsrStart(): Boolean = true

    /** 任务结束后不自动恢复：用户可能已切走，自动播放会回到未知位置。 */
    fun shouldResumeAfterAsr(): Boolean = false
}
