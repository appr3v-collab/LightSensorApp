package com.example.lightsensorapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.lightsensorapp.data.model.SessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM recording_sessions ORDER BY created_at DESC, id DESC")
    fun getAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM recording_sessions ORDER BY created_at DESC, id DESC")
    suspend fun getAllSessionsSnapshot(): List<SessionEntity>

    @Query("SELECT * FROM recording_sessions WHERE id = :sessionId LIMIT 1")
    fun getSessionById(sessionId: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM recording_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionSnapshot(sessionId: Long): SessionEntity?

    @Query("SELECT COUNT(*) FROM recording_sessions")
    suspend fun countSessions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionEntity): Long

    @Query("UPDATE recording_sessions SET name = :name, notes = :notes WHERE id = :sessionId")
    suspend fun updateSessionMeta(sessionId: Long, name: String, notes: String)

    @Query(
        "UPDATE recording_sessions " +
            "SET sample_count = :count, min_lux = :minLux, max_lux = :maxLux, avg_lux = :avgLux " +
            "WHERE id = :sessionId"
    )
    suspend fun updateSessionStats(
        sessionId: Long,
        count: Int,
        minLux: Float?,
        maxLux: Float?,
        avgLux: Float?
    )

    @Query("DELETE FROM recording_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)
}
