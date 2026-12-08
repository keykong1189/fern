package com.vidlingo.feature.subtitle

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.ui.WindowSize
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** P1.3 UI 验收：说话人前缀不在气泡显示（用户要求），且不参与挖空/模糊。 */
@RunWith(AndroidJUnit4::class)
class SubtitleSpeakerOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val cue = Cue(
        startMs = 1_000L,
        endMs = 3_000L,
        zh = "你在干什么？",
        en = "What are you doing?",
        raw = "What are you doing?\n你在干什么？",
        speakerId = 0,
    )

    @Test
    fun speakerPrefixHiddenWithNormalSubtitle() {
        composeRule.setContent {
            MaterialTheme {
                SubtitleOverlay(cue = cue, windowSize = WindowSize.COMPACT, maskMode = MaskMode.NONE)
            }
        }
        composeRule.onNodeWithText("[S1]").assertDoesNotExist()
        composeRule.onNodeWithText("What are you doing?").assertExists()
    }

    @Test
    fun speakerPrefixHiddenUnderClozeMask() {
        composeRule.setContent {
            MaterialTheme {
                SubtitleOverlay(cue = cue, windowSize = WindowSize.COMPACT, maskMode = MaskMode.CLOZE)
            }
        }
        composeRule.onNodeWithText("[S1]").assertDoesNotExist()
    }

    @Test
    fun unlabeledCueHasNoPrefix() {
        composeRule.setContent {
            MaterialTheme {
                SubtitleOverlay(
                    cue = cue.copy(speakerId = null),
                    windowSize = WindowSize.COMPACT,
                    maskMode = MaskMode.NONE,
                )
            }
        }
        composeRule.onNodeWithText("[S1]").assertDoesNotExist()
    }
}
