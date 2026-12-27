package com.kalyx.app.data.repository

import android.content.Context
import com.kalyx.app.data.model.LiveAudioState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LiveAudioSession {
    private var manager: LiveAudioManager? = null
    private var activeChatId: String? = null
    private var activePeerName: String = ""

    private val _currentChatId = MutableStateFlow<String?>(null)
    val currentChatId: StateFlow<String?> = _currentChatId.asStateFlow()

    private val _currentPeerName = MutableStateFlow("")
    val currentPeerName: StateFlow<String> = _currentPeerName.asStateFlow()

    fun getOrCreate(
        context: Context,
        chatId: String,
        currentUid: String,
        currentName: String,
        peerName: String
    ): LiveAudioManager {
        val existing = manager
        if (existing != null && activeChatId == chatId) {
            return existing
        }
        // Only tear down the old room if the user switches to a different chat's call
        if (existing != null && activeChatId != chatId && existing.state.value.active) {
            return existing
        }
        existing?.release()

        return LiveAudioManager(
            context = context.applicationContext,
            chatId = chatId,
            currentUid = currentUid,
            currentName = currentName
        ).also {
            manager = it
            activeChatId = chatId
            activePeerName = peerName
            _currentChatId.value = chatId
            _currentPeerName.value = peerName
        }
    }

    fun activeManager(): LiveAudioManager? = manager
    fun activeState(): StateFlow<LiveAudioState>? = manager?.state

    fun endCall() {
        manager?.stop()
        _currentChatId.value = null
        _currentPeerName.value = ""
    }
}
