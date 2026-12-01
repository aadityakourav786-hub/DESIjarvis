package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String, // "USER", "JARVIS", "SYSTEM"
    val text: String,
    val sourceTag: String = "GEMINI AI", // "GEMINI AI", "OFFLINE CORE", "LIVE WEB", "DEVICE", "SAFE GUARD"
    val actionUrl: String? = null,
    val actionLabel: String? = null,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
