package com.kalyx.app.data.model

data class User(
    val uid: String = "",
    val username: String = "",      // lowercase, unique handle (no @)
    val displayName: String = "",
    val email: String = "",
    val accentHex: String = "#6366F1",
    val createdAt: Long = System.currentTimeMillis(),
    val publicKey: String = "",
    val fcmToken: String = "",
    val avatarUrl: String = ""
)
