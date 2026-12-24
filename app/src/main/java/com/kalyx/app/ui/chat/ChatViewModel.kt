package com.kalyx.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalyx.app.data.model.LiveDraft
import com.kalyx.app.data.model.Message
import com.kalyx.app.data.model.User
import com.kalyx.app.data.repository.AuthRepository
import com.kalyx.app.data.repository.ChatRepository
import com.kalyx.app.data.repository.LiveModeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val currentUser: User? = null,
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isLiveModeEnabled: Boolean = false,
    val isPeerOnline: Boolean = false,
    val peerLiveDraft: LiveDraft = LiveDraft(),
    val isSending: Boolean = false
)

class ChatViewModel(
    private val chatId: String,
    private val peerUid: String,
    private val authRepo: AuthRepository = AuthRepository(),
    private val chatRepo: ChatRepository = ChatRepository(),
    private val liveRepo: LiveModeRepository = LiveModeRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val currentUid: String = authRepo.currentUser?.uid.orEmpty()

    init {
        if (currentUid.isNotBlank()) {
            viewModelScope.launch {
                val user = chatRepo.getUser(currentUid)
                _uiState.update { it.copy(currentUser = user) }
                chatRepo.clearUnread(chatId, currentUid)
            }
        }
        viewModelScope.launch {
            chatRepo.observeMessages(chatId).collect { list ->
                _uiState.update { it.copy(messages = list) }
                if (currentUid.isNotBlank()) {
                    chatRepo.clearUnread(chatId, currentUid)
                }
            }
        }
        if (peerUid.isNotBlank()) {
            viewModelScope.launch {
                liveRepo.observePresence(peerUid).collect { online ->
                    _uiState.update { it.copy(isPeerOnline = online) }
                }
            }
            viewModelScope.launch {
                liveRepo.observePeerLiveDraft(chatId, peerUid).collect { draft ->
                    _uiState.update { it.copy(peerLiveDraft = draft) }
                }
            }
        }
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

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        val sender = _uiState.value.currentUser ?: return
        if (text.isEmpty() || _uiState.value.isSending) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, inputText = "") }
            // Immediately clear the ephemeral live draft
            liveRepo.updateLiveDraft(chatId, currentUid, active = false, draft = "")
            chatRepo.sendMessage(chatId, sender, peerUid, text)
            _uiState.update { it.copy(isSending = false) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (currentUid.isNotBlank()) {
            liveRepo.updateLiveDraft(chatId, currentUid, active = false, draft = "")
        }
    }
}
