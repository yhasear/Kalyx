package com.kalyx.app.data.model

import com.google.firebase.Timestamp

enum class VaultFilter(val label: String) {
    ALL("All"),
    POLLS("Polls"),
    CHECKLISTS("Checklists"),
    LINKS("Links")
}

data class VaultItem(
    val id: String = "",
    val chatId: String = "",
    val messageId: String = "",
    val parentThreadId: String? = null,
    val peerUid: String = "",
    val peerName: String = "",
    val peerUsername: String = "",
    val senderName: String = "",
    val type: String = "TEXT", // TEXT, POLL, CHECKLIST
    val text: String = "",
    val savedAt: Timestamp? = null
) {
    val hasLink: Boolean
        get() = URL_REGEX.containsMatchIn(text)

    fun matches(filter: VaultFilter): Boolean = when (filter) {
        VaultFilter.ALL -> true
        VaultFilter.POLLS -> type.equals("POLL", ignoreCase = true)
        VaultFilter.CHECKLISTS -> type.equals("CHECKLIST", ignoreCase = true)
        VaultFilter.LINKS -> hasLink
    }

    companion object {
        private val URL_REGEX = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
    }
}
