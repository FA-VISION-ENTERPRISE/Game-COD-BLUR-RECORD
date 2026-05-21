package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiLogDao {
    @Query("SELECT * FROM ai_log_records ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<AiLogRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AiLogRecord)

    @Query("DELETE FROM ai_log_records")
    suspend fun clearAllLogs()
}
