package com.example.data

import kotlinx.coroutines.flow.Flow

class MatchRepository(private val matchDao: MatchDao) {
    val allRecords: Flow<List<MatchRecord>> = matchDao.getAllRecords()
    val totalKills: Flow<Int?> = matchDao.getTotalKills()
    val highScore: Flow<Int?> = matchDao.getHighScore()
    val maxPeakViewers: Flow<Int?> = matchDao.getMaxPeakViewers()

    suspend fun insert(record: MatchRecord) {
        matchDao.insertRecord(record)
    }

    suspend fun clearHistory() {
        matchDao.clearHistory()
    }
}
