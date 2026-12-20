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
    @Query("SELECT * FROM light_readings ORDER BY timestamp ASC")
    fun getAllReadingsAscending(): Flow<List<LightReading>>

    @Query("SELECT * FROM light_readings ORDER BY timestamp ASC")
    suspend fun getAllReadingsSnapshot(): List<LightReading>

    @Query("SELECT * FROM light_readings WHERE session_id = :sessionId ORDER BY timestamp ASC")
    fun getAllReadingsForSessionAscending(sessionId: Long): Flow<List<LightReading>>

    @Query("SELECT * FROM light_readings WHERE session_id = :sessionId ORDER BY timestamp ASC")
    suspend fun getAllReadingsForSessionSnapshot(sessionId: Long): List<LightReading>

    @Query("SELECT * FROM light_readings WHERE session_id = :sessionId ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentReadingsForSession(sessionId: Long, limit: Int): Flow<List<LightReading>>

    @Query("SELECT * FROM light_readings WHERE session_id = :sessionId AND timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    fun getReadingsForSessionSince(sessionId: Long, sinceTimestamp: Long): Flow<List<LightReading>>

    @Query("SELECT MAX(timestamp) FROM light_readings WHERE session_id = :sessionId")
    fun getLatestTimestampForSession(sessionId: Long): Flow<Long?>

    @Query("SELECT COUNT(*) FROM light_readings WHERE session_id = :sessionId")
    fun getReadingCountForSession(sessionId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM light_readings")
    fun getTotalReadingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM light_readings WHERE session_id = :sessionId AND proximity_covered = 1")
    fun getCoveredReadingCountForSession(sessionId: Long): Flow<Int>

    @Query(
        "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, " +
            "CASE WHEN SUM(sample_interval_ms) > 0 " +
            "THEN CAST((SUM(lux * sample_interval_ms) / SUM(sample_interval_ms)) AS REAL) " +
            "ELSE AVG(lux) END AS avgLux " +
            "FROM light_readings WHERE session_id = :sessionId"
    )
    fun getStatsForSession(sessionId: Long): Flow<ReadingStats>

    @Query(
        "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, " +
            "CASE WHEN SUM(sample_interval_ms) > 0 " +
            "THEN CAST((SUM(lux * sample_interval_ms) / SUM(sample_interval_ms)) AS REAL) " +
            "ELSE AVG(lux) END AS avgLux " +
            "FROM light_readings WHERE session_id = :sessionId AND proximity_covered = 0"
    )
    fun getStatsForSessionExcludingCovered(sessionId: Long): Flow<ReadingStats>

    @Query(
        "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, " +
            "CASE WHEN SUM(sample_interval_ms) > 0 " +
            "THEN CAST((SUM(lux * sample_interval_ms) / SUM(sample_interval_ms)) AS REAL) " +
            "ELSE AVG(lux) END AS avgLux " +
            "FROM light_readings WHERE session_id = :sessionId AND timestamp >= :sinceTimestamp"
    )
    fun getStatsForSessionSince(sessionId: Long, sinceTimestamp: Long): Flow<ReadingStats>

    @Query(
        "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, " +
            "CASE WHEN SUM(sample_interval_ms) > 0 " +
            "THEN CAST((SUM(lux * sample_interval_ms) / SUM(sample_interval_ms)) AS REAL) " +
            "ELSE AVG(lux) END AS avgLux " +
            "FROM light_readings WHERE session_id = :sessionId AND timestamp >= :sinceTimestamp AND proximity_covered = 0"
    )
    fun getStatsForSessionSinceExcludingCovered(sessionId: Long, sinceTimestamp: Long): Flow<ReadingStats>

    @Query(
        "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, " +
            "CASE WHEN SUM(sample_interval_ms) > 0 " +
            "THEN CAST((SUM(lux * sample_interval_ms) / SUM(sample_interval_ms)) AS REAL) " +
            "ELSE AVG(lux) END AS avgLux " +
            "FROM light_readings WHERE session_id = :sessionId"
    )
    suspend fun getStatsSnapshotForSession(sessionId: Long): ReadingStats

    @Query(
        "SELECT * FROM light_readings " +
            "WHERE session_id = :sessionId AND proximity_covered = 0 " +
            "AND (pitch_deg IS NOT NULL OR azimuth_deg IS NOT NULL) " +
            "ORDER BY lux DESC LIMIT 1"
    )
    fun getPeakDirectionalReadingForSession(sessionId: Long): Flow<LightReading?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: LightReading): Long

    @Query("UPDATE light_readings SET bookmark_note = :note WHERE id = :readingId")
    suspend fun updateBookmarkNote(readingId: Long, note: String?)

    @Query("DELETE FROM light_readings WHERE session_id = :sessionId")
    suspend fun clearSessionReadings(sessionId: Long)

    @Query("DELETE FROM light_readings")
    suspend fun clearAll()
}
