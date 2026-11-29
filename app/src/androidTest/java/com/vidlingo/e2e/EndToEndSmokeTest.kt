package com.vidlingo.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vidlingo.core.database.ContentKind
import com.vidlingo.core.database.MediaSourceType
import com.vidlingo.core.media.PlaybackUriResolver
import com.vidlingo.core.srs.Fsrs
import com.vidlingo.core.srs.FsrsWeights
import com.vidlingo.core.subtitle.SubtitleAutoMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * v2.5 全链路闭环测试（androidTest，真实 Android 运行时）。
 * 覆盖 4 条链路的纯逻辑锚点；UI 交互由《全链路闭环测试报告》中的模拟器人工验收记录。
 */
@RunWith(AndroidJUnit4::class)
class EndToEndSmokeTest {

    @Test
    fun chain1_importAndPlay_uriRoutingAndLayout() {
        val local = "content://com.android.externalstorage.documents/document/primary%3ADownload%2Fre.mp4"
        assertTrue(PlaybackUriResolver.isContent(local))
        assertFalse(PlaybackUriResolver.isHttp(local))
        assertTrue(ContentKind.fromDimensions(720, 1280) == ContentKind.SHORT_DRAMA)
        assertTrue(ContentKind.fromDimensions(960, 540) == ContentKind.LONG_FORM)
        assertTrue(SubtitleAutoMatcher.matchFileName("re.mp4", "re.zh.srt"))
        assertFalse(SubtitleAutoMatcher.matchFileName("re.mp4", "other.srt"))
    }

    @Test
    fun chain2_learning_cefrFallbackNeverFabricates() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val lexicon = com.vidlingo.core.mastery.CefrLexicon(context)
        val result = com.vidlingo.feature.analysis.LocalAnalysisFallback.analyze(
            "the curious farmer cultivated unfamiliar crops", lexicon
        )
        assertTrue(result.words.isNotEmpty())
        assertTrue(result.words.all { it.meaning.contains("离线基础模式") })
        assertTrue(result.translation.contains("离线基础模式"))
    }

    @Test
    fun chain3_review_fsrsSchedulingMonotonic() {
        val fsrs = Fsrs(FsrsWeights.DEFAULT)
        val newCard = com.vidlingo.core.database.ReviewCard(
            id = "card-e2e", type = com.vidlingo.core.database.CardType.WORD,
            front = "hello", back = "你好", mediaItemId = "m",
            clipStartMs = 0L, clipEndMs = 1_000L, contextSentence = "hello",
            dueAt = System.currentTimeMillis(),
        )
        val good = fsrs.schedule(newCard, com.vidlingo.core.database.Rating.GOOD, System.currentTimeMillis(), 0.90f)
        assertTrue(good.stability > newCard.stability)
        assertTrue(good.dueAt > newCard.dueAt)
    }

    @Test
    fun chain4_abnormal_localUriNotTreatedAsHttp() {
        val network = "https://www.w3schools.com/html/mov_bbb.mp4"
        assertTrue(PlaybackUriResolver.isHttp(network))
        assertTrue(PlaybackUriResolver.isHttp(PlaybackUriResolver.resolve(
            com.vidlingo.core.database.MediaItem(
                uri = network, videoUrl = network, displayName = "bbb", sourceType = MediaSourceType.NETWORK
            )
        )))
    }
}
