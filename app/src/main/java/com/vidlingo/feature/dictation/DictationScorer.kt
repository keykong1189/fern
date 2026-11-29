package com.vidlingo.feature.dictation

object DictationScorer {
    private val WEAK_FORMS = setOf(
        "a", "an", "the", "of", "to", "in", "on", "at", "for", "with", "and", "or", "is", "are", "was", "were",
    )

    /** 缩写保持一致：保留 can't / they're 原样，仅去标点与小写化。 */
    fun tokenize(text: String): List<String> = Regex("[A-Za-z]+(?:'[A-Za-z]+)?")
        .findAll(text.lowercase())
        .map { it.value }
        .toList()

    fun score(expectedText: String, actualText: String): List<TokenResult> {
        val expected = tokenize(expectedText)
        val actual = tokenize(actualText)
        val n = expected.size
        val m = actual.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (expected[i] == actual[j]) dp[i + 1][j + 1] + 1
                else maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }

        val matched = mutableListOf<Pair<Int, Int>>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                expected[i] == actual[j] -> {
                    matched.add(i to j)
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> i++
                else -> j++
            }
        }
        val matchedE = matched.map { it.first }.toSet()
        val matchedA = matched.map { it.second }.toSet()
        val result = mutableMapOf<Int, TokenResult>()
        matched.forEach { (ei, ai) ->
            result[ei] = TokenResult(expected[ei], actual[ai], TokenStatus.CORRECT)
        }

        val unmatchedE = (0 until n).filter { it !in matchedE }.toMutableList()
        val unmatchedA = (0 until m).filter { it !in matchedA }.toMutableList()
        val extra = mutableListOf<TokenResult>()

        while (unmatchedE.isNotEmpty() && unmatchedA.isNotEmpty()) {
            var bestE = unmatchedE[0]
            var bestA = unmatchedA[0]
            var bestDistance = Int.MAX_VALUE
            for (ei in unmatchedE) {
                for (ai in unmatchedA) {
                    val distance = kotlin.math.abs(ei - ai)
                    if (distance < bestDistance) {
                        bestDistance = distance
                        bestE = ei
                        bestA = ai
                    }
                }
            }
            val e = expected[bestE]
            val a = actual[bestA]
            val confusion = ConfusionRules.classify(e, a)
            val status = when {
                confusion != null -> TokenStatus.PHONETIC
                editDistance(e, a) <= maxOf(1, (e.length * 0.2).toInt()) -> TokenStatus.SPELLING
                else -> TokenStatus.WRONG
            }
            result[bestE] = TokenResult(
                expected = e,
                actual = a,
                status = status,
                note = confusion?.reason ?: if (status == TokenStatus.SPELLING) "拼写接近" else "用词或听辨错误",
                ipa = confusion?.ipa.orEmpty(),
            )
            unmatchedE.remove(bestE)
            unmatchedA.remove(bestA)
        }
        unmatchedE.forEach { index ->
            val e = expected[index]
            result[index] = TokenResult(
                expected = e,
                actual = null,
                status = TokenStatus.MISSING,
                note = if (e in WEAK_FORMS) "弱读漏听（冠词/介词等）" else "漏写",
            )
        }
        unmatchedA.forEach { index -> extra.add(TokenResult("", actual[index], TokenStatus.EXTRA, "多写")) }

        return result.toSortedMap().values.toList() + extra
    }

    fun editDistance(a: String, b: String): Int {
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
        return dp[b.length]
    }
}
