package com.kalyx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kalyx.app.data.repository.LiveAudioSession
import com.kalyx.app.ui.theme.*

@Composable
fun ActiveCallReturnBar(
    onReturnToChat: (chatId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeChatId by LiveAudioSession.currentChatId.collectAsState()
    val peerName by LiveAudioSession.currentPeerName.collectAsState()
    val audioStateFlow = LiveAudioSession.activeState()
    val audioState = audioStateFlow?.collectAsState()?.value

    val isVisible = activeChatId != null && audioState?.active == true

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val chatId = activeChatId ?: return@AnimatedVisibility
        val state = audioState ?: return@AnimatedVisibility

        Surface(
            color = CyanPulseMuted.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(HairlineStrokeWidth, CyanPulse.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clickable { onReturnToChat(chatId) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .background(SurfaceCarbon, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Active Live Audio",
                        tint = CyanPulse,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LivePulseIndicator(
                            color = CyanPulse,
                            isPulsing = true,
                            size = 6.dp
                        )
                        Text(
                            text = if (state.isConnected) "LIVE AUDIO · CONNECTED" else "LIVE AUDIO · CONNECTING",
                            style = KalyxMono.LiveBadge.copy(color = CyanPulse),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (peerName.isNotBlank()) "Tap to return · $peerName" else "Tap to return to call",
                        style = KalyxTypography.bodyMedium.copy(color = TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { LiveAudioSession.activeManager()?.toggleMute() },
                    modifier = Modifier
                        .size(34.dp)
                        .background(SurfaceGraphite, CircleShape)
                ) {
                    Icon(
                        imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (state.isMuted) "Unmute" else "Mute",
                        tint = if (state.isMuted) ErrorRose else TextPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = { LiveAudioSession.endCall() },
                    modifier = Modifier
                        .size(34.dp)
                        .background(ErrorRose.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "End call",
                        tint = ErrorRose,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
