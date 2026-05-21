package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_log_records")
data class AiLogRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val toolType: String,      // "Interpreter", "Circle to Search", "Note Summarize", "Sketch to Image", "Photo Remaster"
    val inputData: String,
    val outputData: String,
    val extras: String = "",   // e.g. languages or labels
    val timestamp: Long = System.currentTimeMillis()
)
