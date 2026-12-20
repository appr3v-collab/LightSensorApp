package com.example.lightsensorapp.data.repository

import com.example.lightsensorapp.data.local.LightDao
import com.example.lightsensorapp.data.local.SessionDao
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.ReadingStats
import com.example.lightsensorapp.data.model.SessionEntity
import kotlinx.coroutines.flow.Flow

class LightRepository(
    private val lightDao: LightDao,
    private val sessionDao: SessionDao
) {
    val allSessions: Flow<List<SessionEntity>> = sessionDao.getAllSessions()
    val allReadingsAscending: Flow<List<LightReading>> = lightDao.getAllReadingsAscending()
    val totalReadingCount: Flow<Int> = lightDao.getTotalReadingCount()

    fun observeSession(sessionId: Long): Flow<SessionEntity?> = sessionDao.getSessionById(sessionId)

    fun getAllReadingsForSessionAscending(sessionId: Long): Flow<List<LightReading>> {
        return lightDao.getAllReadingsForSessionAscending(sessionId)
    }

    fun getRecentReadingsForSession(sessionId: Long, limit: Int): Flow<List<LightReading>> {
        return lightDao.getRecentReadingsForSession(sessionId, limit)
    }

    fun getReadingsForSessionSince(sessionId: Long, sinceTimestamp: Long): Flow<List<LightReading>> {
        return lightDao.getReadingsForSessionSince(sessionId, sinceTimestamp)
    }

    fun getLatestTimestampForSession(sessionId: Long): Flow<Long?> {
        return lightDao.getLatestTimestampForSession(sessionId)
    }

    fun getReadingCountForSession(sessionId: Long): Flow<Int> {
        return lightDao.getReadingCountForSession(sessionId)
    }

    fun getCoveredReadingCountForSession(sessionId: Long): Flow<Int> {
        return lightDao.getCoveredReadingCountForSession(sessionId)
    }

    fun getStatsForSession(sessionId: Long, excludeCovered: Boolean): Flow<ReadingStats> {
        return if (excludeCovered) {
            lightDao.getStatsForSessionExcludingCovered(sessionId)
        } else {
            lightDao.getStatsForSession(sessionId)
        }
    }

    fun getStatsForSessionSince(
        sessionId: Long,
        sinceTimestamp: Long,
        excludeCovered: Boolean
    ): Flow<ReadingStats> {
        return if (excludeCovered) {
            lightDao.getStatsForSessionSinceExcludingCovered(sessionId, sinceTimestamp)
        } else {
            lightDao.getStatsForSessionSince(sessionId, sinceTimestamp)
        }
    }

    fun getPeakDirectionalReadingForSession(sessionId: Long): Flow<LightReading?> {
        return lightDao.getPeakDirectionalReadingForSession(sessionId)
    }

    suspend fun ensureSessionExists(preferredSessionId: Long): Long {
        if (sessionDao.getSessionSnapshot(preferredSessionId) != null) {
            return preferredSessionId
        }
        val existing = sessionDao.getAllSessionsSnapshot().firstOrNull()
        if (existing != null) {
            return existing.id
        }
        return sessionDao.insertSession(
            SessionEntity(
                name = "Default Session",
                createdAt = System.currentTimeMillis(),
                notes = ""
            )
        )
    }

    suspend fun createSession(name: String, notes: String = ""): Long {
        return sessionDao.insertSession(
            SessionEntity(
                name = name.trim().ifEmpty { "Session" },
                createdAt = System.currentTimeMillis(),
                notes = notes.trim()
            )
        )
    }

    suspend fun updateSessionMeta(sessionId: Long, name: String, notes: String) {
        sessionDao.updateSessionMeta(sessionId, name.trim().ifEmpty { "Session" }, notes.trim())
    }

    suspend fun deleteSession(sessionId: Long) {
        lightDao.clearSessionReadings(sessionId)
        sessionDao.deleteSession(sessionId)
    }

    suspend fun getAllSessionsSnapshot(): List<SessionEntity> = sessionDao.getAllSessionsSnapshot()

    suspend fun getAllReadingsSnapshot(): List<LightReading> = lightDao.getAllReadingsSnapshot()

    suspend fun getAllReadingsForSessionSnapshot(sessionId: Long): List<LightReading> {
        return lightDao.getAllReadingsForSessionSnapshot(sessionId)
    }

    suspend fun insertReading(reading: LightReading) {
        lightDao.insertReading(reading)
        refreshSessionStats(reading.sessionId)
    }

    suspend fun updateBookmarkNote(readingId: Long, note: String?) {
        lightDao.updateBookmarkNote(readingId, note)
    }

    suspend fun refreshSessionStats(sessionId: Long) {
        val stats = lightDao.getStatsSnapshotForSession(sessionId)
        sessionDao.updateSessionStats(
            sessionId = sessionId,
            count = stats.count,
            minLux = stats.minLux,
            maxLux = stats.maxLux,
            avgLux = stats.avgLux
        )
    }

    suspend fun clearSessionReadings(sessionId: Long) {
        lightDao.clearSessionReadings(sessionId)
        refreshSessionStats(sessionId)
    }

    suspend fun clearAll() {
        lightDao.clearAll()
        sessionDao.getAllSessionsSnapshot().forEach { session ->
            refreshSessionStats(session.id)
        }
    }
}
