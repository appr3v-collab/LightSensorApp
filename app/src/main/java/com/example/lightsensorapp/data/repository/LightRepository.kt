package com.example.lightsensorapp.data.repository

import com.example.lightsensorapp.data.local.LightDao
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.ReadingStats
import kotlinx.coroutines.flow.Flow

class LightRepository(private val lightDao: LightDao) {
    val allReadings: Flow<List<LightReading>> = lightDao.getAllReadings()
    val allReadingsAscending: Flow<List<LightReading>> = lightDao.getAllReadingsAscending()
    val readingCount: Flow<Int> = lightDao.getReadingCount()
    val coveredReadingCount: Flow<Int> = lightDao.getCoveredReadingCount()
    val latestTimestamp: Flow<Long?> = lightDao.getLatestTimestamp()
    val overallStats: Flow<ReadingStats> = lightDao.getOverallStats()
    val overallStatsExcludingCovered: Flow<ReadingStats> = lightDao.getOverallStatsExcludingCovered()
    val peakDirectionalReading: Flow<LightReading?> = lightDao.getPeakDirectionalReading()

    fun getRecentReadings(limit: Int): Flow<List<LightReading>> {
        return lightDao.getRecentReadings(limit)
    }

    fun getReadingsSince(sinceTimestamp: Long): Flow<List<LightReading>> {
        return lightDao.getReadingsSince(sinceTimestamp)
    }

    fun getStatsSince(sinceTimestamp: Long, excludeCovered: Boolean): Flow<ReadingStats> {
        return if (excludeCovered) {
            lightDao.getStatsSinceExcludingCovered(sinceTimestamp)
        } else {
            lightDao.getStatsSince(sinceTimestamp)
        }
    }

    fun getOverallStats(excludeCovered: Boolean): Flow<ReadingStats> {
        return if (excludeCovered) overallStatsExcludingCovered else overallStats
    }

    suspend fun getAllReadingsSnapshot(): List<LightReading> {
        return lightDao.getAllReadingsSnapshot()
    }

    suspend fun insertReading(reading: LightReading) {
        lightDao.insertReading(reading)
    }

    suspend fun clearAll() {
        lightDao.clearAll()
    }
}
