package com.example.data

import kotlinx.coroutines.flow.Flow

class GalaxyAiRepository(private val aiLogDao: AiLogDao) {
    val allLogs: Flow<List<AiLogRecord>> = aiLogDao.getAllLogs()

    suspend fun insertLog(log: AiLogRecord) {
        aiLogDao.insertLog(log)
    }

    suspend fun clearHistory() {
        aiLogDao.clearAllLogs()
    }
}
