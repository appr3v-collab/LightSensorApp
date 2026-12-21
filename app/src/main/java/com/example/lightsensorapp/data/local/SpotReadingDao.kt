package com.example.lightsensorapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.lightsensorapp.data.model.SpotReadingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SpotReadingDao {
    @Query("SELECT * FROM spot_readings ORDER BY timestamp DESC")
    fun getAllSpotReadings(): Flow<List<SpotReadingEntity>>

    @Query("SELECT * FROM spot_readings ORDER BY timestamp DESC")
    suspend fun getAllSpotReadingsSnapshot(): List<SpotReadingEntity>

    @Query("SELECT DISTINCT spot_label FROM spot_readings ORDER BY spot_label ASC")
    fun getDistinctSpotLabels(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpotReading(reading: SpotReadingEntity): Long

    @Query("DELETE FROM spot_readings WHERE id = :id")
    suspend fun deleteSpotReading(id: Long)

    @Query("DELETE FROM spot_readings")
    suspend fun clearAllSpotReadings()
}
