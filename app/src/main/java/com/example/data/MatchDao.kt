package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Query("SELECT * FROM match_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<MatchRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: MatchRecord)

    @Query("SELECT SUM(kills) FROM match_records")
    fun getTotalKills(): Flow<Int?>

    @Query("SELECT MAX(score) FROM match_records")
    fun getHighScore(): Flow<Int?>

    @Query("SELECT MAX(peakViewers) FROM match_records")
    fun getMaxPeakViewers(): Flow<Int?>

    @Query("DELETE FROM match_records")
    suspend fun clearHistory()
}
