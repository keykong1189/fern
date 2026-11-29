package com.vidlingo.feature.media

/** v1.8 植物园问候语：按本地时间段切换，媒体库「今日目标」旁展示。 */
object DailyGreeting {
    fun forHour(hour: Int): String = when (hour) {
        in 5..10 -> "早安，该浇花了"
        in 11..13 -> "午安，给知识晒晒太阳"
        in 14..18 -> "下午好，来一场灌溉"
        in 19..22 -> "晚安前，读一小段吧"
        else -> "夜深了，别忘给花浇水"
    }
}
