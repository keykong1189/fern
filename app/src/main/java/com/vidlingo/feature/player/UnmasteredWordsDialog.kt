package com.vidlingo.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vidlingo.core.database.WordEntry
import com.vidlingo.core.mastery.MasteryPolicy

/** 本集未掌握词清单：过滤已掌握 + CEFR_BASIC，按次数降序，支持全部/单个加入 SRS。 */
@Composable
fun UnmasteredWordsDialog(
    entries: List<WordEntry>,
    masteredWords: Set<String>,
    onDismiss: () -> Unit,
    onAddAll: (List<String>) -> Unit,
    onAddOne: (String) -> Unit,
) {
    val candidates = entries
        .filter { !MasteryPolicy.isKnownWithoutReview(it.word) && it.word !in masteredWords }
        .sortedByDescending { it.count }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(androidx.compose.material3.MaterialTheme.colorScheme.surface)
                .padding(16.dp),
        ) {
            Text("本集未掌握词（${candidates.size}）")
            Button(
                onClick = { onAddAll(candidates.map { it.word }); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("全部加入 SRS") }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(candidates) { entry ->
                    Row(Modifier.fillMaxWidth().padding(8.dp)) {
                        Text("${entry.word} ×${entry.count}", Modifier.weight(1f))
                        Button(onClick = { onAddOne(entry.word) }, Modifier) { Text("加入") }
                    }
                }
            }
            Button(onClick = onDismiss, Modifier.fillMaxWidth()) { Text("关闭") }
        }
    }
}
