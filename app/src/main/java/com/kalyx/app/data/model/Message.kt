package com.kalyx.app.data.model

data class Message(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "TEXT",      // TEXT, MEDIA_CARD
    val timestamp: Long = System.currentTimeMillis()
)
