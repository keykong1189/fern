package com.vidlingo.feature.media

/** v3.9：首页时段问候，纯函数便于 JVM 单测。 */
object SoftGreetingPolicy {
    fun forHour(hour: Int): String = when (hour) {
        in 5..10 -> "早安，今天也长出新叶"
        in 11..13 -> "午安，给知识晒晒太阳"
        in 14..18 -> "下午好，来一场灌溉"
        in 19..22 -> "晚上好，读一小段吧"
        else -> "夜深了，让叶子静静休息"
    }
}
