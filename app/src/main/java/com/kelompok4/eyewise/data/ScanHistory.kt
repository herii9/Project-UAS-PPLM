package com.kelompok4.eyewise.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.*

@Entity(tableName = "scan_history")
data class ScanHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val message: String,
    val isTired: Boolean,
    val confidence: Float,
    val timestamp: Long = System.currentTimeMillis()
)