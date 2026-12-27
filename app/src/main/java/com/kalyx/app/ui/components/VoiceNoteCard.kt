package com.kalyx.app.ui.components

import android.media.MediaPlayer
import android.media.PlaybackParams
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kalyx.app.data.model.Message
import com.kalyx.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun VoiceNoteCard(
    message: Message,
    isSelf: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val url = message.audioUrl ?: return
    val bars = remember(message.waveform) {
        if (message.waveform.isNotEmpty()) message.waveform else List(28) { 0.35f }
    }

    var isPlaying by remember(url) { mutableStateOf(false) }
    var progress by remember(url) { mutableStateOf(0f) }
    var speed by remember(url) { mutableStateOf(1f) }
    var durationMs by remember(url) { mutableStateOf(message.audioDurationMs.coerceAtLeast(1000L)) }
    var player by remember(url) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(url) {
        onDispose {
            player?.release()
            player = null
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            val mp = player ?: break
            if (mp.isPlaying && mp.duration > 0) {
                progress = (mp.currentPosition.toFloat() / mp.duration).coerceIn(0f, 1f)
            }
            delay(80L)
        }
    }

    fun applySpeed(mp: MediaPlayer, nextSpeed: Float) {
        runCatching {
            val params = PlaybackParams().setSpeed(nextSpeed)
            mp.playbackParams = params
        }
    }

    fun togglePlay() {
        val existing = player
        if (existing != null) {
            if (isPlaying) {
                existing.pause()
                isPlaying = false
            } else {
                applySpeed(existing, speed)
                existing.start()
                isPlaying = true
            }
            return
        }

        val mp = MediaPlayer().apply {
            setDataSource(url)
            setOnPreparedListener { ready ->
                durationMs = ready.duration.toLong().coerceAtLeast(1000L)
                applySpeed(ready, speed)
                ready.start()
                isPlaying = true
            }
            setOnCompletionListener {
                isPlaying = false
                progress = 0f
            }
            prepareAsync()
        }
        player = mp
    }

    fun seekTo(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        progress = clamped
        player?.let { mp ->
            if (mp.duration > 0) {
                mp.seekTo((mp.duration * clamped).toInt())
            }
        }
    }

    val accent = if (isSelf) ElectricIndigo else CyanPulse

    Box(
        contentAlignment = if (isSelf) Alignment.CenterEnd else Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .pointerInput(message.id) {
                detectTapGestures(onLongPress = { onLongPress() })
            }
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.Top
        ) {
            if (!isSelf) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(
                horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (isSelf) "YOU · VOICE" else "${message.senderName.uppercase()} · VOICE",
                    style = KalyxMono.LiveBadge.copy(color = accent),
                    modifier = Modifier.padding(bottom = 5.dp)
                )

                Surface(
                    color = SurfaceCarbon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(accent.copy(alpha = 0.16f), CircleShape)
                                .clickable { togglePlay() }
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Scrubbable Waveform Bars
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .pointerInput(url) {
                                    detectTapGestures { offset ->
                                        seekTo(offset.x / size.width.toFloat())
                                    }
                                }
                        ) {
                            bars.forEachIndexed { idx, amp ->
                                val barFraction = idx.toFloat() / bars.size.coerceAtLeast(1)
                                val played = barFraction <= progress
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(amp.coerceIn(0.18f, 1f))
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (played) accent else TextMuted.copy(alpha = 0.35f))
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatVoiceDuration((durationMs * (1f - if (isPlaying) progress else 0f)).toLong()),
                                style = KalyxMono.Timestamp.copy(color = TextSecondary)
                            )
                            Surface(
                                color = SurfaceGraphite,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .clickable {
                                        val next = when (speed) {
                                            1f -> 1.5f
                                            1.5f -> 2f
                                            else -> 1f
                                        }
                                        speed = next
                                        player?.let { applySpeed(it, next) }
                                    }
                            ) {
                                Text(
                                    text = if (speed == 1f) "1x" else if (speed == 1.5f) "1.5x" else "2x",
                                    style = KalyxMono.LiveBadge.copy(color = TextPrimary),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isSelf) {
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(accent)
                )
            }
        }
    }
}

private fun formatVoiceDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
