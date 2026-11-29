package com.vidlingo.core.garden

import com.vidlingo.core.database.PlantCollection
import com.vidlingo.core.database.PlantDao
import com.vidlingo.core.database.PlantState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class GardenRepository @Inject constructor(
    private val dao: PlantDao,
) {
    val plant: Flow<PlantState?> = dao.observe()
    val collection: Flow<List<PlantCollection>> = dao.observeCollection()

    private val mutex = Mutex()

    /** 根据今日 XP 幂等结算水滴；从复习页/听写拿到的 XP 变化都会走到这里。 */
    suspend fun syncXp(todayXp: Int): Unit = mutex.withLock {
        val current = ensurePlanted()
        val today = LocalDate.now()
        val refreshed = PlantGrowth.refreshWither(current, today)
        val updated = PlantGrowth.syncFromXp(refreshed, todayXp, today)
        if (updated != current) dao.update(updated)
    }

    suspend fun refreshWither(): Unit = mutex.withLock {
        val current = ensurePlanted()
        val updated = PlantGrowth.refreshWither(current, LocalDate.now())
        if (updated != current) dao.update(updated)
    }

    suspend fun water(): PlantGrowth.WaterResult = mutex.withLock {
        val current = ensurePlanted()
        val result = PlantGrowth.water(current, System.currentTimeMillis(), Random.nextInt())
        dao.update(result.state)
        if (result.bloomed) {
            dao.addToCollection(
                PlantCollection(varietyName = current.plantType, bloomedAt = System.currentTimeMillis()),
            )
        }
        result
    }

    private suspend fun ensurePlanted(): PlantState =
        dao.current() ?: PlantState().also { dao.update(it) }
}
