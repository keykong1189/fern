package com.vidlingo.feature.vocabulary

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatTime(ms: Long): String =
    "%02d:%02d".format(ms / 60_000, (ms / 1_000) % 60)

internal fun formatDue(ms: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))

/** v3.5.4：生词本卡片只保留日期，避免「下次复习 11-29 15:53 · 复习 0 次」折行掉字。 */
internal fun formatDueShort(ms: Long): String =
    SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(ms))
