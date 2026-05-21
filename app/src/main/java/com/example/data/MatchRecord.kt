package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_records")
data class MatchRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val score: Int,          // Social Media Shares / Score
    val kills: Int,          // Total enemies eliminated
    val slideKills: Int,     // Kills achieved while sliding (CoD-style!)
    val headshots: Int,      // Clean precision kills
    val peakViewers: Int,    // Peak virtual viewers on the screen-recording
    val survivalTime: Int,   // Matches duration in seconds
    val recTime: Int,        // Time spent with REC active (seconds)
    val timestamp: Long = System.currentTimeMillis()
)
