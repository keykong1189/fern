package com.vidlingo.feature.media

import org.junit.Assert.assertEquals
import org.junit.Test

class SoftGreetingPolicyTest {
    @Test
    fun `greeting follows local hour`() {
        assertEquals("早安，今天也长出新叶", SoftGreetingPolicy.forHour(5))
        assertEquals("午安，给知识晒晒太阳", SoftGreetingPolicy.forHour(12))
        assertEquals("下午好，来一场灌溉", SoftGreetingPolicy.forHour(15))
        assertEquals("晚上好，读一小段吧", SoftGreetingPolicy.forHour(21))
        assertEquals("夜深了，让叶子静静休息", SoftGreetingPolicy.forHour(2))
    }
}
