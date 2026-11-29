package com.vidlingo.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.mastery.CefrLexicon
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.text.SubtitleTextLayout

/** CEFR 高亮色：B1 绿 / B2 橙 / C1+ 红。 */
fun cefrColor(level: CefrLevel?): Color = when (level?.rank ?: 0) {
    3 -> Color(0xFF66BB6A)
    4 -> Color(0xFFFFB74D)
    in 5..6 -> Color(0xFFEF5350)
    else -> Color.White
}

/** 脚本视图：时间戳 + 双语 + CEFR 高亮；当前句高亮，已掌握句变灰（COMPACT 全屏 / EXPANDED 侧栏复用）。 */
@Composable
fun ScriptSheet(
    cues: List<Cue>,
    currentCue: Cue?,
    masteredStarts: Set<Long>,
    userLevel: CefrLevel,
    lexicon: CefrLexicon,
    onSeek: (Long) -> Unit,
    onWordClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.background(Color(0xFF121212))) {
        items(cues, key = { it.startMs }) { cue ->
            val isCurrent = cue.startMs == currentCue?.startMs
            val mastered = cue.startMs in masteredStarts
            val textColor = if (mastered) Color(0xFF9E9E9E) else Color.White
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSeek(cue.startMs) }
                    .background(if (isCurrent) Color(0xFF37474F) else Color.Transparent)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row {
                    Text(
                        "%02d:%02d".format(cue.startMs / 60_000, (cue.startMs / 1000) % 60),
                        color = Color(0xFFB0BEC5), fontSize = 11.sp,
                    )
                    Text("  ", fontSize = 11.sp)
                    Text(cue.zh, color = textColor, fontSize = 14.sp, maxLines = 2)
                }
                // v3.5.4：保留原文（数字/标点完整），仅对真实单词挂 annotation + CEFR 染色。
                val display = remember(cue.en) { SubtitleTextLayout.normalize(cue.en) }
                val annotated = remember(display, textColor, userLevel, lexicon) {
                    SubtitleTextLayout.annotate(display) { token ->
                        val level = lexicon.levelOf(token)
                        SpanStyle(color = if (lexicon.aboveLevel(token, userLevel)) cefrColor(level) else textColor)
                    }
                }
                ClickableText(
                    annotated,
                    modifier = Modifier.heightIn(min = 24.dp),
                    style = TextStyle(fontSize = 14.sp, color = textColor, lineHeight = 17.sp),
                    onClick = { offset ->
                        annotated.getStringAnnotations("word", offset, offset).firstOrNull()?.let { onWordClick(it.item) }
                    },
                )
            }
        }
    }
}
