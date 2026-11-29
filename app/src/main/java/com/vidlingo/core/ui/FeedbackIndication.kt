package com.vidlingo.core.ui

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import kotlinx.coroutines.launch

/**
 * v3.5.3 全局反馈入口：所有走 LocalIndication 的 clickable / M3 组件统一获得
 * 可见水波纹（暗色/毛玻璃底使用高对比色）+ 轻量触觉。
 * 触觉只认 PressInteraction.Press，不跟滚动/拖动走；设置开关关闭时完全静默。
 */
internal class FeedbackIndication(
    private val delegate: IndicationNodeFactory,
    private val haptics: HapticFeedback,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FeedbackNode(delegate, interactionSource, haptics)

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)

    private class FeedbackNode(
        ripple: IndicationNodeFactory,
        source: InteractionSource,
        haptics: HapticFeedback,
    ) : DelegatingNode() {
        init {
            delegate(ripple.create(source))
            delegate(object : Modifier.Node() {
                override fun onAttach() {
                    coroutineScope.launch {
                        source.interactions.collect { interaction ->
                            // TextHandleMove 是 Android 上最轻的一档，等价于极轻的「哒」。
                            if (interaction is PressInteraction.Press) {
                                HapticPulse.perform(haptics)
                            }
                        }
                    }
                }
            })
        }
    }
}
