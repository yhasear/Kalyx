package com.kalyx.app.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.kalyx.app.data.crypto.KalyxE2EE
import com.kalyx.app.data.model.LiveDraft
import com.kalyx.app.data.model.Message
import com.kalyx.app.data.model.User
import com.kalyx.app.data.repository.AuthRepository
import com.kalyx.app.data.repository.ChatRepository
import com.kalyx.app.data.repository.CloudinaryUploader
import com.kalyx.app.data.repository.LiveModeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ChatUiState(
    val currentUser: User? = null,
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isLiveModeEnabled: Boolean = false,
    val isPeerOnline: Boolean = false,
    val peerLastSeen: Long = 0L,
    val peerLiveDraft: LiveDraft = LiveDraft(),
    val isSending: Boolean = false,
    // Phase 2 — Step 1: Message Interactions & Control
    val replyingTo: Message? = null,
    val editingMessage: Message? = null,
    val bookmarkedIds: Set<String> = emptySet(),
    val selectedMessage: Message? = null,
    // Phase 2 — Step 2: SplitThread
    val threadParent: Message? = null,
    val expandedThreadIds: Set<String> = emptySet(),
    // Phase 2 — Step 3: Rich Editorial Utility Cards
    val showUtilitySheet: Boolean = false,
    // Phase 3 — Step 2: In-Chat Search
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    // Phase 3 — Step 3: Disappearing Messages
    val disappearDurationMs: Long? = null,
    val showTimerSheet: Boolean = false,
    // Phase 4 — Steps 2 & 3: Voice Notes & Media Uploads
    val isUploadingMedia: Boolean = false,
    val mediaError: String? = null,
    // Phase 5 — Step 1: End-to-End Encryption
    val peerPublicKey: String = ""
)

class ChatViewModel(
    private val appContext: Context,
    private val chatId: String,
    private val peerUid: String,
    private val peerName: String = "",
    private val peerUsername: String = "",
    private val authRepo: AuthRepository = AuthRepository(),
    private val chatRepo: ChatRepository = ChatRepository(),
    private val liveRepo: LiveModeRepository = LiveModeRepository(),
    private val uploader: CloudinaryUploader = CloudinaryUploader()
) : ViewModel() {

    private val db = FirebaseFirestore.getInstance()

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val currentUid: String = authRepo.currentUser?.uid.orEmpty()

    private var rawMessagesCache: List<Message> = emptyList()
    private var peerKeyListener: ListenerRegistration? = null

    init {
        if (currentUid.isNotBlank()) {
            // Ensure our EC P-256 public key exists locally and is published to Firestore
            val myPublicKey = KalyxE2EE.getOrCreatePublicKeyBase64(appContext)
            db.collection("users").document(currentUid).update("publicKey", myPublicKey)

            viewModelScope.launch {
                val user = chatRepo.getUser(currentUid)
                _uiState.update { it.copy(currentUser = user) }
                chatRepo.clearUnread(chatId, currentUid)
            }
            viewModelScope.launch {
                chatRepo.observeBookmarkedIds(currentUid, chatId).collect { ids ->
                    _uiState.update { it.copy(bookmarkedIds = ids) }
                }
            }
        }

        if (peerUid.isNotBlank()) {
            // Live-observe peer's E2EE public key so messages decrypt as soon as it arrives
            peerKeyListener = db.collection("users")
                .document(peerUid)
                .addSnapshotListener { snap, _ ->
                    val pubKey = snap?.getString("publicKey").orEmpty()
                    if (pubKey != _uiState.value.peerPublicKey) {
                        _uiState.update { it.copy(peerPublicKey = pubKey) }
                        publishDecryptedMessages()
                    }
                }

            viewModelScope.launch {
                liveRepo.observePresenceStatus(peerUid).collect { status ->
                    _uiState.update {
                        it.copy(
                            isPeerOnline = status.online,
                            peerLastSeen = status.lastSeen
                        )
                    }
                }
            }
            viewModelScope.launch {
                liveRepo.observePeerLiveDraft(chatId, peerUid).collect { draft ->
                    _uiState.update { it.copy(peerLiveDraft = draft) }
                }
            }
        }

        viewModelScope.launch {
            chatRepo.observeMessages(chatId).collect { list ->
                rawMessagesCache = list
                val visible = publishDecryptedMessages()
                if (currentUid.isNotBlank()) {
                    chatRepo.clearUnread(chatId, currentUid)
                    markMessagesAsRead(visible)
                }
            }
        }
    }

    private fun publishDecryptedMessages(): List<Message> {
        val now = System.currentTimeMillis()
        val peerPub = _uiState.value.peerPublicKey

        val visible = rawMessagesCache
            .filter { it.expiresAt == null || it.expiresAt > now }
            .map { msg ->
                if (!msg.deleted && msg.e2eeVersion == 1 && !msg.iv.isNullOrBlank()) {
                    val decrypted = if (peerPub.isNotBlank()) {
                        KalyxE2EE.decryptMessage(
                            context = appContext,
                            peerPublicKeyBase64 = peerPub,
                            chatId = chatId,
                            messageId = msg.id,
                            ciphertextBase64 = msg.text,
                            ivBase64 = msg.iv
                        ) ?: "🔒 Unable to decrypt"
                    } else {
                        "🔒 Waiting for key…"
                    }
                    msg.copy(text = decrypted)
                } else {
                    msg
                }
            }

        _uiState.update { it.copy(messages = visible) }
        return visible
    }

    fun onInputChange(value: String) {
        _uiState.update { it.copy(inputText = value) }
        if (_uiState.value.isLiveModeEnabled && currentUid.isNotBlank()) {
            liveRepo.updateLiveDraft(
                chatId = chatId,
                uid = currentUid,
                active = value.isNotEmpty(),
                draft = value
            )
        }
    }

    fun toggleLiveMode() {
        val next = !_uiState.value.isLiveModeEnabled
        _uiState.update { it.copy(isLiveModeEnabled = next) }
        if (currentUid.isNotBlank()) {
            val currentText = _uiState.value.inputText
            liveRepo.updateLiveDraft(
                chatId = chatId,
                uid = currentUid,
                active = next && currentText.isNotEmpty(),
                draft = if (next) currentText else ""
            )
        }
    }

    // Phase 3 — Step 2: In-Chat Search & Pinned Messages
    fun toggleSearch() {
        _uiState.update {
            val next = !it.isSearchOpen
            it.copy(isSearchOpen = next, searchQuery = if (next) it.searchQuery else "")
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun togglePinMessage(msg: Message) {
        if (chatId.isBlank() || msg.id.isBlank()) return
        db.collection("conversations")
            .document(chatId)
            .collection("messages")
            .document(msg.id)
            .update("pinned", !msg.pinned)
    }

    // Phase 3 — Step 3: Read Receipts & Disappearing Messages
    private fun markMessagesAsRead(messages: List<Message>) {
        if (chatId.isBlank() || currentUid.isBlank()) return
        val unreadIncoming = messages.filter { msg ->
            msg.id.isNotBlank() &&
                msg.senderId != currentUid &&
                !msg.deleted &&
                !msg.readBy.contains(currentUid)
        }
        if (unreadIncoming.isEmpty()) return

        val batch = db.batch()
        val messagesRef = db.collection("conversations")
            .document(chatId)
            .collection("messages")
        unreadIncoming.forEach { msg ->
            batch.update(messagesRef.document(msg.id), "readBy", FieldValue.arrayUnion(currentUid))
        }
        batch.commit()
    }

    fun openTimerSheet() = _uiState.update {
        it.copy(showTimerSheet = true)
    }

    fun dismissTimerSheet() = _uiState.update {
        it.copy(showTimerSheet = false)
    }

    fun setDisappearDuration(durationMs: Long?) = _uiState.update {
        it.copy(disappearDurationMs = durationMs)
    }

    fun clearMediaError() = _uiState.update {
        it.copy(mediaError = null)
    }

    // Phase 4 — Step 2: Async Voice Notes
    fun sendVoiceNote(file: File, durationMs: Long, waveform: List<Float>) {
        val sender = _uiState.value.currentUser ?: run {
            file.delete()
            return
        }
        val duration = _uiState.value.disappearDurationMs
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true, mediaError = null) }
            try {
                val upload = uploader.uploadFile(
                    file = file,
                    resourceType = "video",
                    mimeType = "audio/mp4"
                )
                upload.onSuccess { url ->
                    chatRepo.sendVoiceNote(
                        chatId = chatId,
                        sender = sender,
                        peerUid = peerUid,
                        audioUrl = url,
                        durationMs = durationMs,
                        waveform = waveform,
                        disappearDurationMs = duration
                    )
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(mediaError = err.message ?: "Failed to upload voice note")
                    }
                }
            } finally {
                file.delete()
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    // Phase 4 — Step 3: Media Sharing (Images)
    fun sendImage(file: File, caption: String? = null) {
        val sender = _uiState.value.currentUser ?: run {
            file.delete()
            return
        }
        val duration = _uiState.value.disappearDurationMs
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true, mediaError = null) }
            try {
                val upload = uploader.uploadFile(
                    file = file,
                    resourceType = "image",
                    mimeType = "image/jpeg"
                )
                upload.onSuccess { url ->
                    chatRepo.sendImage(
                        chatId = chatId,
                        sender = sender,
                        peerUid = peerUid,
                        imageUrl = url,
                        caption = caption,
                        disappearDurationMs = duration
                    )
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(mediaError = err.message ?: "Failed to upload photo")
                    }
                }
            } finally {
                file.delete()
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    fun selectMessage(msg: Message) = _uiState.update {
        it.copy(selectedMessage = msg)
    }

    fun dismissSheet() = _uiState.update {
        it.copy(selectedMessage = null)
    }

    fun openUtilitySheet() = _uiState.update {
        it.copy(showUtilitySheet = true)
    }

    fun dismissUtilitySheet() = _uiState.update {
        it.copy(showUtilitySheet = false)
    }

    fun sendPoll(question: String, options: List<String>) {
        val sender = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            chatRepo.sendPoll(chatId, sender, peerUid, question, options)
        }
    }

    fun votePoll(msg: Message, optionIndex: Int) {
        if (currentUid.isBlank()) return
        val alreadyVoted = msg.pollVotes[optionIndex.toString()]?.contains(currentUid) == true
        viewModelScope.launch {
            chatRepo.votePoll(chatId, msg.id, optionIndex, currentUid, alreadyVoted)
        }
    }

    fun sendChecklist(title: String, items: List<String>) {
        val sender = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            chatRepo.sendChecklist(chatId, sender, peerUid, title, items)
        }
    }

    fun toggleChecklistItem(msg: Message, itemIndex: Int, newDone: Boolean) {
        viewModelScope.launch {
            chatRepo.toggleChecklistItem(chatId, msg.id, itemIndex, newDone)
        }
    }

    fun startReply(msg: Message) = _uiState.update {
        it.copy(replyingTo = msg, editingMessage = null, threadParent = null)
    }

    fun startEdit(msg: Message) = _uiState.update {
        it.copy(editingMessage = msg, replyingTo = null, threadParent = null, inputText = msg.text)
    }

    fun startThreadReply(rootMessage: Message) = _uiState.update {
        it.copy(
            threadParent = rootMessage,
            replyingTo = null,
            editingMessage = null,
            expandedThreadIds = it.expandedThreadIds + rootMessage.id
        )
    }

    fun toggleThreadExpanded(rootMessageId: String) = _uiState.update { state ->
        val next = if (state.expandedThreadIds.contains(rootMessageId)) {
            state.expandedThreadIds - rootMessageId
        } else {
            state.expandedThreadIds + rootMessageId
        }
        state.copy(expandedThreadIds = next)
    }

    fun cancelComposerContext() = _uiState.update {
        it.copy(replyingTo = null, editingMessage = null, threadParent = null, inputText = "")
    }

    fun toggleReaction(msg: Message, emoji: String) {
        if (currentUid.isBlank()) return
        val active = msg.reactions[emoji]?.contains(currentUid) == true
        viewModelScope.launch {
            chatRepo.toggleReaction(chatId, msg.id, emoji, currentUid, active)
        }
    }

    fun toggleBookmark(msg: Message) {
        if (currentUid.isBlank()) return
        val saved = _uiState.value.bookmarkedIds.contains(msg.id)
        viewModelScope.launch {
            chatRepo.toggleBookmark(
                uid = currentUid,
                chatId = chatId,
                peerUid = peerUid,
                peerName = peerName,
                peerUsername = peerUsername,
                message = msg,
                currentlySaved = saved
            )
        }
    }

    fun deleteForBoth(msg: Message) {
        val isLast = _uiState.value.messages.lastOrNull()?.id == msg.id
        viewModelScope.launch {
            chatRepo.deleteMessageForBoth(chatId, msg.id, isLast)
        }
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        val sender = _uiState.value.currentUser ?: return
        if (text.isEmpty() || _uiState.value.isSending) return

        val editing = _uiState.value.editingMessage
        val replying = _uiState.value.replyingTo
        val threadRoot = _uiState.value.threadParent
        val durationMs = _uiState.value.disappearDurationMs
        val peerPub = _uiState.value.peerPublicKey

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSending = true,
                    inputText = "",
                    editingMessage = null,
                    replyingTo = null,
                    threadParent = null,
                    expandedThreadIds = if (threadRoot != null) {
                        it.expandedThreadIds + threadRoot.id
                    } else {
                        it.expandedThreadIds
                    }
                )
            }
            // Immediately clear the ephemeral live draft
            liveRepo.updateLiveDraft(chatId, currentUid, active = false, draft = "")

            if (editing != null) {
                val isLast = _uiState.value.messages.lastOrNull()?.id == editing.id
                if (peerPub.isNotBlank()) {
                    val payload = KalyxE2EE.encryptMessage(
                        context = appContext,
                        peerPublicKeyBase64 = peerPub,
                        chatId = chatId,
                        messageId = editing.id,
                        plaintext = text
                    )
                    val updates = hashMapOf<String, Any?>(
                        "text" to payload.ciphertextBase64,
                        "iv" to payload.ivBase64,
                        "e2eeVersion" to payload.e2eeVersion,
                        "editedAt" to System.currentTimeMillis()
                    )
                    db.collection("conversations")
                        .document(chatId)
                        .collection("messages")
                        .document(editing.id)
                        .update(updates)
                    if (isLast) {
                        db.collection("conversations").document(chatId)
                            .update("lastMessage", "🔒 Encrypted message")
                    }
                } else {
                    chatRepo.editMessage(chatId, editing.id, text, isLast)
                }
            } else {
                val now = System.currentTimeMillis()
                val msgRef = db.collection("conversations")
                    .document(chatId)
                    .collection("messages")
                    .document()

                val (finalText, iv, e2eeVersion) = if (peerPub.isNotBlank()) {
                    val payload = KalyxE2EE.encryptMessage(
                        context = appContext,
                        peerPublicKeyBase64 = peerPub,
                        chatId = chatId,
                        messageId = msgRef.id,
                        plaintext = text
                    )
                    Triple(payload.ciphertextBase64, payload.ivBase64, payload.e2eeVersion)
                } else {
                    Triple(text, null, 0)
                }

                val expiresAt = durationMs?.let { now + it }
                val message = Message(
                    id = msgRef.id,
                    senderId = sender.uid,
                    senderName = sender.displayName,
                    text = finalText,
                    type = "TEXT",
                    timestamp = now,
                    replyToId = replying?.id,
                    replyToSender = replying?.senderName,
                    replyToPreview = replying?.text?.take(80),
                    parentThreadId = threadRoot?.id,
                    expiresAt = expiresAt,
                    e2eeVersion = e2eeVersion,
                    iv = iv
                )
                msgRef.set(message)

                val preview = if (e2eeVersion == 1) "🔒 Encrypted message" else text
                db.collection("conversations").document(chatId).update(
                    mapOf(
                        "lastMessage" to preview,
                        "lastTimestamp" to now,
                        "unread.$peerUid" to FieldValue.increment(1)
                    )
                )
            }

            _uiState.update { it.copy(isSending = false) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        peerKeyListener?.remove()
        if (currentUid.isNotBlank()) {
            liveRepo.updateLiveDraft(chatId, currentUid, active = false, draft = "")
        }
    }
}
