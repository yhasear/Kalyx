package com.kalyx.app.data.model

data class Message(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "TEXT", // "TEXT", "POLL", "CHECKLIST", "VOICE", "IMAGE"
    val timestamp: Long = 0L,
    // Phase 2 — Step 1 fields (backward compatible with Phase 1 docs)
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToPreview: String? = null,
    val reactions: Map<String, List<String>> = emptyMap(), // emoji -> list of uids
    val editedAt: Long? = null,
    val deleted: Boolean = false,
    // Phase 2 — Step 2: SplitThread
    val parentThreadId: String? = null,
    // Phase 2 — Step 3: Rich Editorial Utility Cards
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, List<String>> = emptyMap(), // optionIndexString -> list of uids
    val checklistItems: List<String> = emptyList(),
    val checklistDone: Map<String, Boolean> = emptyMap(), // itemIndexString -> checked
    // Phase 3 — Step 2: Pinned Messages
    val pinned: Boolean = false,
    // Phase 3 — Step 3: Read Receipts & Disappearing Messages
    val readBy: List<String> = emptyList(),
    val expiresAt: Long? = null,
    // Phase 4 — Step 2: Async Voice Notes
    val audioUrl: String? = null,
    val audioDurationMs: Long = 0L,
    val waveform: List<Float> = emptyList(),
    // Phase 4 — Step 3: Media Sharing
    val imageUrl: String? = null,
    val imageCaption: String? = null,
    // Phase 5 — Step 1: End-to-End Encryption
    val e2eeVersion: Int = 0,
    val iv: String? = null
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
