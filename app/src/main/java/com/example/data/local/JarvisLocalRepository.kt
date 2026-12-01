package com.example.data.local

import kotlinx.coroutines.flow.Flow

class JarvisLocalRepository(private val dao: JarvisDao) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val actionLogs: Flow<List<ActionLogEntity>> = dao.observeActionLogs()

    suspend fun addMessage(message: ChatMessageEntity) {
        dao.insertMessage(message)
    }

    suspend fun getRecentMessages(limit: Int = 14): List<ChatMessageEntity> {
        return dao.getRecentMessages(limit).reversed()
    }

    suspend fun clearMessages() {
        dao.clearMessages()
    }

    suspend fun logAction(actionTitle: String, category: String, status: String) {
        dao.insertActionLog(
            ActionLogEntity(
                actionTitle = actionTitle,
                category = category,
                status = status
            )
        )
    }

    suspend fun clearLogs() {
        dao.clearActionLogs()
    }
}
