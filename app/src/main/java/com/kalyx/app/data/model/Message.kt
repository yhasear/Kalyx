package com.kalyx.app.data.model

data class Message(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "TEXT",
    val timestamp: Long = 0L,
    // Phase 2 — Step 1 fields (backward compatible with Phase 1 docs)
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToPreview: String? = null,
    val reactions: Map<String, List<String>> = emptyMap(), // emoji -> list of uids
    val editedAt: Long? = null,
    val deleted: Boolean = false,
    // Phase 2 — Step 2: SplitThread
    val parentThreadId: String? = null
)

data class VaultItem(
    val id: String = "", // "${chatId}_${messageId}"
    val chatId: String = "",
    val messageId: String = "",
    val senderName: String = "",
    val text: String = "",
    val originalTimestamp: Long = 0L,
    val savedAt: Long = 0L
)
