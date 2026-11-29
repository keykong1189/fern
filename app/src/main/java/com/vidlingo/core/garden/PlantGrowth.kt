package com.vidlingo.core.garden

import com.vidlingo.core.database.PlantState
import java.time.LocalDate
import java.time.ZoneId

/** v1.8 知识养花：纯逻辑，无 Android 依赖，便于 JVM 单测。 */
object PlantGrowth {
    const val MAX_LEVEL = 5
    const val MAX_XP = 100
    const val MAX_DROPS = 100
    const val XP_PER_DROP = 10
    const val DAILY_DROP_CAP = 10

    /** 图鉴品种；满级开花后随机切到下一颗种子。v1.8.3 扩充到 8 种，均有独立 Canvas 剪影。 */
    val VARIETIES = listOf(
        "蕨芽", "晨露苔", "燕麦草", "橄榄枝", "夜来香", "苔玫瑰", "仙人掌", "铃兰",
    )

    data class WaterResult(
        val state: PlantState,
        val leveledUp: Boolean,
        val bloomed: Boolean,
        val message: String,
    )

    /** 每 10 XP 产 1 滴，每日最多 10 滴；按日期去重，重复调用幂等。 */
    fun syncFromXp(state: PlantState, todayXp: Int, today: LocalDate): PlantState {
        val earned = if (state.dropDate == today.toString()) state.dropsEarnedToday else 0
        val target = (todayXp / XP_PER_DROP).coerceIn(0, DAILY_DROP_CAP)
        val gained = (target - earned).coerceAtLeast(0)
        return state.copy(
            waterDrops = (state.waterDrops + gained).coerceIn(0, MAX_DROPS),
            dropsEarnedToday = earned + gained,
            dropDate = today.toString(),
        )
    }

    /** 连续 3 天未学习（以浇水时间计）变灰黄。 */
    fun refreshWither(state: PlantState, today: LocalDate): PlantState {
        val last = state.lastWateredAt.takeIf { it > 0 }?.let {
            java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
        } ?: return state
        val withered = !state.isWithered && last.isBefore(today.minusDays(3))
        return if (withered) state.copy(isWithered = true) else state
    }

    /** 消耗 1 滴 → 10 XP；满 100 升一级；5 级满 XP 开花并重置为下一颗种子。 */
    fun water(state: PlantState, nowMillis: Long, seedIndex: Int): WaterResult {
        if (state.waterDrops < 1) return WaterResult(state, false, false, "水滴不足，先去学习吧")
        val xp = state.currentXp + XP_PER_DROP
        var level = state.currentLevel
        var remain = xp
        var leveledUp = false
        if (remain >= MAX_XP) {
            remain -= MAX_XP
            level++
            leveledUp = true
        }
        val bloomed = level > MAX_LEVEL || (level == MAX_LEVEL && remain >= MAX_XP)
        val next = if (bloomed) {
            state.copy(
                currentLevel = 1,
                currentXp = 0,
                waterDrops = state.waterDrops - 1,
                plantType = nextVariety(state.plantType, seedIndex),
                lastWateredAt = nowMillis,
                isWithered = false,
            )
        } else {
            state.copy(
                currentLevel = level.coerceIn(1, MAX_LEVEL),
                currentXp = remain,
                waterDrops = state.waterDrops - 1,
                lastWateredAt = nowMillis,
                isWithered = false,
            )
        }
        val message = when {
            bloomed -> "已收入温室图鉴，并生成新种子"
            state.isWithered -> "你把我唤醒了，今天你灌溉了我"
            leveledUp -> "长高了一截，今天你灌溉了我"
            else -> "今天你灌溉了我"
        }
        return WaterResult(next, leveledUp, bloomed, message)
    }

    fun nextVariety(current: String, seedIndex: Int): String {
        if (VARIETIES.size <= 1) return current
        val currentIndex = VARIETIES.indexOf(current).coerceAtLeast(0)
        val step = 1 + (kotlin.math.abs(seedIndex) % (VARIETIES.size - 1))
        return VARIETIES[(currentIndex + step) % VARIETIES.size]
    }
}
