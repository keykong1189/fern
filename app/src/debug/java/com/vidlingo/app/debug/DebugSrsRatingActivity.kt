package com.vidlingo.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.feature.analysis.WordInfo
import com.vidlingo.feature.cloze.ClozeGenerator
import com.vidlingo.feature.cloze.ClozeMode
import com.vidlingo.feature.cloze.ClozeTelemetry
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Debug-only: collect real SRS grades so userGap has variance before recalibration. */
class DebugSrsRatingActivity : ComponentActivity() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface RatingEntryPoint {
        fun cueDao(): CueDao
        fun reviewCardDao(): ReviewCardDao
        fun srsRepository(): SrsRepository
        fun userMasteryProvider(): UserMasteryProvider
    }

    private data class Item(val word: String, val mediaItemId: String, val cue: Cue)
    private data class UiState(
        val index: Int = 0,
        val total: Int = 0,
        val word: String = "loading…",
        val context: String = "",
        val done: Boolean = false,
    )

    private val state = mutableStateOf(UiState())
    private var items: List<Item> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VidLingoTheme {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val ui = state.value
                    Text("SRS 真实分级", style = MaterialTheme.typography.headlineSmall)
                    Text("${ui.index}/${ui.total} · 按真实记忆情况给该词评分")
                    Spacer(Modifier.height(16.dp))
                    Text(ui.word, style = MaterialTheme.typography.displaySmall)
                    Text(ui.context, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.weight(1f))
                    if (!ui.done) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { rate(Rating.AGAIN) }, modifier = Modifier.weight(1f)) { Text("忘记") }
                            Button(onClick = { rate(Rating.HARD) }, modifier = Modifier.weight(1f)) { Text("困难") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { rate(Rating.GOOD) }, modifier = Modifier.weight(1f)) { Text("记得") }
                            Button(onClick = { rate(Rating.EASY) }, modifier = Modifier.weight(1f)) { Text("简单") }
                        }
                    } else {
                        Text("完成。请返回 userGap 校准采样页重新采样。")
                    }
                }
            }
        }
        loadItems()
    }

    private fun loadItems() {
        val ep = EntryPointAccessors.fromApplication(applicationContext, RatingEntryPoint::class.java)
        lifecycleScope.launch(Dispatchers.IO) {
            val entities = ep.cueDao().all().filter { it.en.isNotBlank() }.take(120)
            ClozeTelemetry.clear()
            val words = linkedSetOf<String>()
            entities.forEach { entity ->
                val result = ClozeGenerator.generate(
                    entity.en, emptyList(), ep.userMasteryProvider(), ClozeMode.CONTENT,
                )
                result.slots.filter { !it.isPhrase }.forEach { words += it.text.lowercase() }
            }
            ClozeTelemetry.clear()
            items = words.take(80).mapNotNull { word ->
                val entity = entities.firstOrNull { it.en.contains(word, ignoreCase = true) } ?: return@mapNotNull null
                Item(
                    word = word,
                    mediaItemId = entity.mediaItemId,
                    cue = Cue(entity.startMs, entity.endMs, entity.zh, entity.en, entity.raw, entity.speakerId),
                )
            }
            show(0)
        }
    }

    private fun rate(rating: Rating) {
        val index = state.value.index
        val item = items.getOrNull(index) ?: return
        val ep = EntryPointAccessors.fromApplication(applicationContext, RatingEntryPoint::class.java)
        lifecycleScope.launch(Dispatchers.IO) {
            val existing = ep.reviewCardDao().findByFrontInsensitive(item.word).isNotEmpty()
            val now = System.currentTimeMillis()
            val id = if (existing) {
                ep.reviewCardDao().findByFrontInsensitive(item.word).first().id
            } else {
                ep.srsRepository().addWordCard(
                    WordInfo(item.word, "", "", ""),
                    item.mediaItemId,
                    item.cue,
                    now,
                    source = "cloze_calibration",
                )
            }
            ep.srsRepository().grade(id, rating, now)
            show(index + 1)
        }
    }

    private suspend fun show(index: Int) {
        if (index >= items.size) {
            withContext(Dispatchers.Main) { state.value = state.value.copy(done = true, index = items.size) }
            return
        }
        val item = items[index]
        withContext(Dispatchers.Main) {
            state.value = UiState(
                index = index,
                total = items.size,
                word = item.word,
                context = item.cue.en,
            )
        }
    }
}
