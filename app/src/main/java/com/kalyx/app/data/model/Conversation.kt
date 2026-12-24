package com.kalyx.app.data.model

data class Conversation(
    val id: String = "",
    val participants: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantUsernames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val updatedAt: Long = 0L,
    val unreadCount: Map<String, Long> = emptyMap()
)
