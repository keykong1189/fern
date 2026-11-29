package com.vidlingo.core.model

/**
 * 视频学习页三档模式（模块 8）。
 * - BLIND  盲听：无字幕、0.75x、可单句循环、可切下一句
 * - VERIFY 验证：Space 显示/隐藏字幕对答案
 * - INTENSIVE 精听：显示字幕 + A-B 循环 + 一键切听写
 */
enum class ListeningMode { BLIND, VERIFY, INTENSIVE }
