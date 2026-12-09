package com.vidlingo.feature.asr

/** 生成字幕对话框的主/次按钮语义；抽成纯逻辑便于单测与复用。 */
enum class AsrDialogAction { START, RETRY, VIEW_SUBTITLES, HARD_OCR, NONE }

object AsrDialogActions {
    fun primary(progress: AsrProgress?): AsrDialogAction = when {
        progress == null -> AsrDialogAction.START
        progress.running -> AsrDialogAction.NONE
        progress.cancelled || progress.failed -> AsrDialogAction.RETRY
        progress.done && progress.cueCount == 0 -> AsrDialogAction.RETRY
        progress.done -> AsrDialogAction.VIEW_SUBTITLES
        else -> AsrDialogAction.START
    }

    /**
     * 失败 / 零字幕时仍保留「识别画面字幕」作为次按钮，避免用户被卡在死路；
     * 成功有字幕时给「重新生成」次按钮——用户删掉旧字幕（或对结果不满意）后必须能重跑，
     * 否则对话框停在「查看字幕」就成了死循环。
     */
    fun secondary(progress: AsrProgress?): AsrDialogAction? = when {
        progress != null && primary(progress) == AsrDialogAction.RETRY -> AsrDialogAction.HARD_OCR
        progress != null && progress.done && progress.cueCount > 0 -> AsrDialogAction.RETRY
        else -> null
    }
}

/** 失败文案拼装：必须把 Worker 透传的具体原因显示出来，不能吞成通用提示。 */
object AsrDialogText {
    fun failure(stage: String): String =
        stage.ifBlank { "生成失败，可重新生成" } +
            "；画面有文字字幕时改用「识别画面字幕」更准确。"

    /** 未配置 LLM Key 时翻译结果为空，提前告知用户，避免误以为识别失败。 */
    fun translationHint(available: Boolean): String? = if (available) {
        null
    } else {
        "未配置翻译服务，本次只生成英文字幕；在设置中配置后会自动翻译中文。"
    }
}
