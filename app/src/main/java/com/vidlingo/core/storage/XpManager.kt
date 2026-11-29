package com.vidlingo.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.xpDataStore: DataStore<Preferences> by preferencesDataStore(name = "vidlingo_xp")

data class XpState(
    val todayXp: Int = 0,
    val streakDays: Int = 0,
    val lastStudyDate: String? = null,
)

/** 纯函数：跨日重置 XP，并按「昨天连续 / 今天累加 / 断签重开」更新连胜。 */
object XpCalculator {
    fun next(state: XpState, amount: Int, today: LocalDate): XpState {
        val last = state.lastStudyDate?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()
        }
        val (xp, streak) = when (last) {
            today -> state.todayXp + amount to state.streakDays
            today.minusDays(1) -> amount to state.streakDays + 1
            else -> amount to 1
        }
        return XpState(
            todayXp = xp.coerceAtLeast(0),
            streakDays = streak.coerceAtLeast(1),
            lastStudyDate = today.toString(),
        )
    }
}

@Singleton
class XpManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val state: Flow<XpState> = context.xpDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            XpState(
                todayXp = prefs[TODAY_XP] ?: 0,
                streakDays = prefs[STREAK_DAYS] ?: 0,
                lastStudyDate = prefs[LAST_STUDY_DATE],
            )
        }

    /** 完成复习/听写后调用；DataStore.edit 串行写入，天然避免并发丢 XP。 */
    suspend fun addXp(amount: Int) {
        if (amount <= 0) return
        context.xpDataStore.edit { prefs ->
            val current = XpState(
                todayXp = prefs[TODAY_XP] ?: 0,
                streakDays = prefs[STREAK_DAYS] ?: 0,
                lastStudyDate = prefs[LAST_STUDY_DATE],
            )
            val updated = XpCalculator.next(current, amount, LocalDate.now())
            prefs[TODAY_XP] = updated.todayXp
            prefs[STREAK_DAYS] = updated.streakDays
            if (updated.lastStudyDate != null) prefs[LAST_STUDY_DATE] = updated.lastStudyDate
            else prefs.remove(LAST_STUDY_DATE)
        }
    }

    /** 同步导入：用远端状态覆盖本地，不再累加。 */
    suspend fun setState(state: XpState) {
        context.xpDataStore.edit { prefs ->
            prefs[TODAY_XP] = state.todayXp.coerceAtLeast(0)
            prefs[STREAK_DAYS] = state.streakDays.coerceAtLeast(0)
            if (state.lastStudyDate == null) prefs.remove(LAST_STUDY_DATE)
            else prefs[LAST_STUDY_DATE] = state.lastStudyDate
        }
    }

    companion object {
        const val DAILY_GOAL_XP = 20
        const val XP_DICTATION_PERFECT = 10
        private val TODAY_XP = intPreferencesKey("today_xp")
        private val STREAK_DAYS = intPreferencesKey("streak_days")
        private val LAST_STUDY_DATE = stringPreferencesKey("last_study_date")
    }
}
