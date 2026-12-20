package com.example.lightsensorapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.ReadingStats
import kotlinx.coroutines.flow.Flow

@Dao
interface LightDao {
    @Query("SELECT * FROM light_readings ORDER BY timestamp DESC")
    fun getAllReadings(): Flow<List<LightReading>>

    @Query("SELECT * FROM light_readings ORDER BY timestamp ASC")
    fun getAllReadingsAscending(): Flow<List<LightReading>>

    @Query("SELECT * FROM light_readings ORDER BY timestamp ASC")
    suspend fun getAllReadingsSnapshot(): List<LightReading>

    @Query("SELECT * FROM light_readings ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentReadings(limit: Int): Flow<List<LightReading>>

    @Query("SELECT * FROM light_readings WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    fun getReadingsSince(sinceTimestamp: Long): Flow<List<LightReading>>

    @Query("SELECT MAX(timestamp) FROM light_readings")
    fun getLatestTimestamp(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM light_readings")
    fun getReadingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM light_readings WHERE proximity_covered = 1")
    fun getCoveredReadingCount(): Flow<Int>

    @Query("SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings")
    fun getOverallStats(): Flow<ReadingStats>

    @Query("SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings WHERE proximity_covered = 0")
    fun getOverallStatsExcludingCovered(): Flow<ReadingStats>

    @Query("SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings WHERE timestamp >= :sinceTimestamp")
    fun getStatsSince(sinceTimestamp: Long): Flow<ReadingStats>

    @Query("SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings WHERE timestamp >= :sinceTimestamp AND proximity_covered = 0")
    fun getStatsSinceExcludingCovered(sinceTimestamp: Long): Flow<ReadingStats>

    @Query("SELECT * FROM light_readings WHERE proximity_covered = 0 AND (pitch_deg IS NOT NULL OR azimuth_deg IS NOT NULL) ORDER BY lux DESC LIMIT 1")
    fun getPeakDirectionalReading(): Flow<LightReading?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: LightReading): Long

    @Query("DELETE FROM light_readings")
    suspend fun clearAll()
}
