package com.vidlingo.feature.asr

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AsrTranslationRepositoryTest {
    @Test
    fun `batches run concurrently and results land in order`() = runBlocking {
        // 5 批、每批 20 句；批次完成顺序故意倒挂：批 0 睡最久。
        val delays = longArrayOf(150, 100, 50, 20, 5)
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)

        val result = translateBatches(
            english = List(100) { index -> "s$index" },
            parallelism = 3,
            onProgress = { _, _ -> },
            translateBatch = { batch ->
                val current = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { prev -> maxOf(prev, current) }
                // 批 0 睡最久：串行执行时 maxInFlight 永远是 1，只有并发才会 >1。
                delay(delays[batch.first().removePrefix("s").toInt() / 20])
                inFlight.decrementAndGet()
                batch.map { "t_$it" }
            },
        )

        assertEquals(100, result.size)
        result.forEachIndexed { index, text -> assertEquals("t_s$index", text) }
        // 并发确实发生：批次重叠执行（延迟倒挂下若串行不可能 >1）。
        assertTrue("expected concurrent batches, maxInFlight=${maxInFlight.get()}", maxInFlight.get() > 1)
    }

    @Test
    fun `failed batch keeps english text slot empty without breaking others`() = runBlocking {
        val result = translateBatches(
            english = List(25) { index -> "s$index" },
            parallelism = 2,
            onProgress = { _, _ -> },
            translateBatch = { batch ->
                if (batch.first() == "s20") error("network down")
                batch.map { "t_$it" }
            },
        )
        // 第 2 批（s20-s24）失败 → 全部空串；第 1 批不受影响。
        assertEquals("t_s0", result[0])
        assertEquals("t_s19", result[19])
        assertTrue(result.drop(20).all { it.isEmpty() })
    }

    @Test
    fun `progress reports cumulative sentence counts`() = runBlocking {
        // translateBatches 并发上报进度：收集容器必须线程安全，否则测试自身会偶发 AIOOBE。
        val progressEvents = java.util.Collections.synchronizedList(mutableListOf<Int>())
        translateBatches(
            english = List(40) { "s$it" },
            parallelism = 3,
            onProgress = { done, total -> progressEvents += done * 100 / total },
            translateBatch = { batch -> batch.map { "t_$it" } },
        )
        assertTrue(progressEvents.isNotEmpty())
        // 批次并发完成，事件顺序不保证单调；只断言有 100% 且不越界。
        assertEquals(100, progressEvents.max())
        assertTrue(progressEvents.all { it in 1..100 })
    }

    @Test
    fun `parallelism parameter actually caps in-flight batches`() = runBlocking {
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)

        translateBatches(
            english = List(100) { "s$it" },
            parallelism = 2,
            onProgress = { _, _ -> },
            translateBatch = { batch ->
                val current = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { prev -> maxOf(prev, current) }
                delay(20)
                inFlight.decrementAndGet()
                batch.map { "t_$it" }
            },
        )

        assertEquals(2, maxInFlight.get())
    }

    @Test
    fun `empty input returns empty without touching translator`() = runBlocking {
        val touched = CompletableDeferred<Unit>()
        val result = translateBatches(
            english = emptyList(),
            parallelism = 3,
            onProgress = { _, _ -> },
            translateBatch = { touched.complete(Unit); emptyList() },
        )
        assertTrue(result.isEmpty())
        assertFalse(touched.isCompleted)
    }
}
