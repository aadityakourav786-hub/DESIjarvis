package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionTitle: String,
    val category: String,
    val status: String, // "EXECUTED", "CONFIRMED", "CANCELLED", "BLOCKED"
    val timestamp: Long = System.currentTimeMillis()
)
