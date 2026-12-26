package com.kalyx.app.ui.components

import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kalyx.app.data.model.LiveAudioState
import com.kalyx.app.ui.theme.*

@Composable
fun LiveAudioBar(
    audioState: LiveAudioState,
    peerName: String,
    onJoin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!audioState.active && !audioState.peerActive) return

    Surface(
        color = CyanPulseMuted,
        border = BorderStroke(HairlineStrokeWidth, CyanPulse.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CyanWaveformBars(isActive = audioState.active && !audioState.isMuted)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        audioState.active && audioState.isConnected -> "LIVE AUDIO · Connected"
                        audioState.active -> "LIVE AUDIO · Connecting…"
                        else -> "$peerName started Live Audio"
                    },
                    style = KalyxMono.LiveBadge.copy(color = CyanPulse),
                    maxLines = 1
                )
                Text(
                    text = when {
                        audioState.active && audioState.isMuted -> "Mic muted"
                        audioState.active -> "Peer-to-peer encrypted"
                        else -> "Tap to join voice stream"
                    },
                    style = KalyxMono.Timestamp.copy(color = TextSecondary),
                    maxLines = 1
                )
            }

            if (audioState.active) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            if (audioState.isMuted) SurfaceGraphite else CyanPulse.copy(alpha = 0.16f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (audioState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Mute",
                        tint = if (audioState.isMuted) TextMuted else CyanPulse,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = onToggleSpeaker,
                    modifier = Modifier
                        .size(34.dp)
                        .background(SurfaceGraphite, CircleShape)
                ) {
                    Icon(
                        imageVector = if (audioState.isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = "Speaker",
                        tint = if (audioState.isSpeakerOn) TextPrimary else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = onEnd,
                    modifier = Modifier
                        .size(34.dp)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "End Live Audio",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Surface(
                    color = CyanPulse,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable { onJoin() }
                ) {
                    Text(
                        text = "JOIN",
                        style = KalyxMono.LiveBadge.copy(color = ObsidianBackground),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BentoLiveAudioPill(modifier: Modifier = Modifier) {
    Surface(
        color = CyanPulseMuted,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(HairlineStrokeWidth, CyanPulse.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Live Audio",
                tint = CyanPulse,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = "AUDIO",
                style = KalyxMono.LiveBadge.copy(color = CyanPulse)
            )
        }
    }
}

@Composable
private fun CyanWaveformBars(isActive: Boolean) {
    val transition = rememberInfiniteTransition(label = "liveAudioWave")
    val heights = listOf(0.45f, 0.9f, 0.6f, 1.0f).mapIndexed { i, target ->
        if (isActive) {
            val anim by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = target,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 420 + (i * 95), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$i"
            )
            anim
        } else {
            0.22f
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(18.dp)
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CyanPulse)
            )
        }
    }
}
