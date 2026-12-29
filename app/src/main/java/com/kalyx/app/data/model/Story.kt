package com.kalyx.app.data.model

data class Story(
    val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarUrl: String = "",
    val mediaUrl: String = "",
    val caption: String = "",
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L,
    val viewers: List<String> = emptyList()
)
