package com.kalyx.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kalyx.app.data.model.Conversation
import com.kalyx.app.data.model.LiveDraft
import com.kalyx.app.data.model.User
import com.kalyx.app.data.repository.AuthRepository
import com.kalyx.app.data.repository.ChatRepository
import com.kalyx.app.data.repository.LiveModeRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class BentoConversationItem(
    val conversation: Conversation,
    val peerUid: String,
    val peerName: String,
    val peerUsername: String,
    val unreadCount: Long,
    val isOnline: Boolean = false,
    val liveDraft: LiveDraft = LiveDraft()
)

data class HomeUiState(
    val currentUser: User? = null,
    val items: List<BentoConversationItem> = emptyList(),
    val isNewChatDialogOpen: Boolean = false,
    val newChatHandle: String = "",
    val newChatError: String? = null,
    val isCreatingChat: Boolean = false
)

class HomeViewModel(
    private val authRepo: AuthRepository = AuthRepository(),
    private val chatRepo: ChatRepository = ChatRepository(),
    private val liveRepo: LiveModeRepository = LiveModeRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val observedPeers = mutableSetOf<String>()
    private val observedLiveChats = mutableSetOf<String>()

    init {
        val uid = authRepo.currentUser?.uid
        if (uid != null) {
            liveRepo.setOnline(uid)
            viewModelScope.launch {
                val user = chatRepo.getUser(uid)
                _uiState.update { it.copy(currentUser = user) }
            }
            viewModelScope.launch {
                chatRepo.observeConversations(uid).collect { list ->
                    val mapped = list.map { conv ->
                        val peerUid = conv.participants.firstOrNull { it != uid }.orEmpty()
                        val existing = _uiState.value.items.find { it.conversation.id == conv.id }
                        BentoConversationItem(
                            conversation = conv,
                            peerUid = peerUid,
                            peerName = conv.participantNames[peerUid] ?: "Unknown",
                            peerUsername = conv.participantUsernames[peerUid] ?: "user",
                            unreadCount = conv.unreadCount[uid] ?: 0L,
                            isOnline = existing?.isOnline ?: false,
                            liveDraft = existing?.liveDraft ?: LiveDraft()
                        )
                    }
                    _uiState.update { it.copy(items = mapped) }

                    mapped.forEach { item ->
                        if (item.peerUid.isNotBlank() && observedPeers.add(item.peerUid)) {
                            watchPeerPresence(item.peerUid)
                        }
                        if (item.peerUid.isNotBlank() && observedLiveChats.add(item.conversation.id)) {
                            watchPeerLiveDraft(item.conversation.id, item.peerUid)
                        }
                    }
                }
            }
        }
    }

    private fun watchPeerPresence(peerUid: String) {
        viewModelScope.launch {
            liveRepo.observePresence(peerUid).collect { online ->
                _uiState.update { state ->
                    state.copy(
                        items = state.items.map {
                            if (it.peerUid == peerUid) it.copy(isOnline = online) else it
                        }
                    )
                }
            }
        }
    }

    private fun watchPeerLiveDraft(chatId: String, peerUid: String) {
        viewModelScope.launch {
            liveRepo.observePeerLiveDraft(chatId, peerUid).collect { draft ->
                _uiState.update { state ->
                    state.copy(
                        items = state.items.map {
                            if (it.conversation.id == chatId) it.copy(liveDraft = draft) else it
                        }
                    )
                }
            }
        }
    }

    fun openNewChatDialog() = _uiState.update {
        it.copy(isNewChatDialogOpen = true, newChatHandle = "", newChatError = null)
    }

    fun dismissNewChatDialog() = _uiState.update {
        it.copy(isNewChatDialogOpen = false, newChatError = null)
    }

    fun onNewChatHandleChange(value: String) = _uiState.update {
        it.copy(newChatHandle = value, newChatError = null)
    }

    fun startNewChat(onOpenChat: (chatId: String, peerUid: String, peerName: String, peerUsername: String) -> Unit) {
        val current = _uiState.value.currentUser ?: return
        val handle = _uiState.value.newChatHandle
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingChat = true, newChatError = null) }
            val result = chatRepo.startConversationByUsername(current, handle)
            result.onSuccess { chatId ->
                val clean = handle.trim().lowercase().removePrefix("@")
                _uiState.update {
                    it.copy(isCreatingChat = false, isNewChatDialogOpen = false, newChatHandle = "")
                }
                val item = _uiState.value.items.find { it.conversation.id == chatId }
                onOpenChat(
                    chatId,
                    item?.peerUid.orEmpty(),
                    item?.peerName ?: clean,
                    item?.peerUsername ?: clean
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isCreatingChat = false, newChatError = err.localizedMessage)
                }
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        authRepo.signOut()
        onSignedOut()
    }
}
