package com.vidlingo.feature.dictation

/** 语音混淆规则库；返回 null 表示不属于已知混淆。 */
object ConfusionRules {
    private val HOMOPHONES = listOf(
        setOf("there", "their", "they're"),
        setOf("to", "too", "two"),
        setOf("your", "you're"),
        setOf("its", "it's"),
    )

    private val TH_S = mapOf(
        "think" to "sink", "three" to "sree", "mouth" to "mouse",
        "thank" to "sank", "thing" to "sing", "path" to "pass",
    )

    private val V_W = mapOf(
        "very" to "wery", "vine" to "wine", "vest" to "west", "event" to "ewent",
    )

    private val CONNECTED = mapOf(
        "want" to "wanna", "going" to "gonna", "kind" to "kinda",
    )

    fun classify(expected: String, actual: String): Confusion? {
        val e = expected.lowercase()
        val a = actual.lowercase()

        HOMOPHONES.firstOrNull { e in it && a in it && e != a }?.let { group ->
            return Confusion("HOMOPHONE", "同音词：${group.joinToString("/")}", "")
        }
        TH_S.entries.firstOrNull { (e == it.key && a == it.value) || (e == it.value && a == it.key) }?.let {
            return Confusion("TH_S", "th 咬舌，不是 s", if (e == it.key) "θ" else "s")
        }
        V_W.entries.firstOrNull { (e == it.key && a == it.value) || (e == it.value && a == it.key) }?.let {
            return Confusion("V_W", "v 上齿咬唇，不是 w", if (e == it.key) "v" else "w")
        }
        if (e.endsWith("tion") && a.endsWith("shun") && prefixClose(e.dropLast(4), a.dropLast(4), 1)) {
            return Confusion("TION_SHUN", "-tion 读 /ʃən/，不是按字母读", "ʃən")
        }
        if (e.endsWith("sion") && a.endsWith("zhun") && prefixClose(e.dropLast(4), a.dropLast(4), 2)) {
            return Confusion("SION_ZHUN", "-sion 读 /ʒən/，不是按字母读", "ʒən")
        }
        CONNECTED.entries.firstOrNull { e == it.key && a == it.value }?.let {
            return Confusion("CONNECTED_SPEECH", "连读弱读：${it.key} to → ${it.value}", "")
        }
        if (e.length == a.length && e.first() == 'w' && a.first() == 'v' && e.drop(1) == a.drop(1)) {
            return Confusion("V_W", "v/w 混淆", "v")
        }
        return null
    }

    private fun prefixClose(a: String, b: String, maxDistance: Int): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var previous = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, previous + if (a[i - 1] == b[j - 1]) 0 else 1)
                previous = temp
            }
        }
        return dp[b.length] <= maxDistance
    }

    data class Confusion(val type: String, val reason: String, val ipa: String)
}
