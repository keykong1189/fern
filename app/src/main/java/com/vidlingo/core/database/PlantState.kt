package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * v1.8 知识养花：全局唯一盆栽（id=1）。
 * dropsEarnedToday/dropDate 用于落实「每日上限 10 滴」，不影响用户可见的五个字段。
 */
@Entity(tableName = "plant_state")
data class PlantState(
    @PrimaryKey val id: Int = 1,
    val currentLevel: Int = 1,
    val currentXp: Int = 0,
    val waterDrops: Int = 0,
    val plantType: String = "蕨芽",
    val lastWateredAt: Long = System.currentTimeMillis(),
    val isWithered: Boolean = false,
    val dropsEarnedToday: Int = 0,
    val dropDate: String? = null,
)

@Entity(tableName = "plant_collection")
data class PlantCollection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val varietyName: String,
    val bloomedAt: Long,
)

@Dao
interface PlantDao {
    @Query("SELECT * FROM plant_state WHERE id = 1")
    fun observe(): Flow<PlantState?>

    @Query("SELECT * FROM plant_state WHERE id = 1")
    suspend fun current(): PlantState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun update(state: PlantState)

    @Query("SELECT * FROM plant_collection ORDER BY bloomedAt DESC")
    fun observeCollection(): Flow<List<PlantCollection>>

    @Insert
    suspend fun addToCollection(entry: PlantCollection)
}
