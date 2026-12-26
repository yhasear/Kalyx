package com.kalyx.app.data.model

data class LiveAudioState(
    val active: Boolean = false,
    val callerUid: String = "",
    val callerName: String = "",
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isConnected: Boolean = false,
    val peerActive: Boolean = false,
    val error: String? = null
)
