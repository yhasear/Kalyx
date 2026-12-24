package com.kalyx.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun BentoTile(
    displayName: String,
    username: String,
    preview: String,
    timestamp: Long,
    unreadCount: Long,
    isOnline: Boolean,
    isLiveDraft: Boolean,
    isFeatured: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = KalyxMotion.snappySpring(),
        label = "tileScale"
    )

    val borderColor = when {
        isLiveDraft -> CyanPulse.copy(alpha = 0.7f)
        unreadCount > 0 -> ElectricIndigo.copy(alpha = 0.85f)
        else -> HairlineBorder
    }

    Surface(
        color = if (isFeatured) SurfaceGraphite else SurfaceCarbon,
        shape = BentoTileShape,
        border = BorderStroke(HairlineStrokeWidth, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .height(if (isFeatured) 146.dp else 156.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Avatar Initial + Status + Timestamp/Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .background(
                                if (isLiveDraft) CyanPulseMuted else ElectricIndigoMuted,
                                CircleShape
                            )
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "K",
                            style = KalyxMono.Handle.copy(
                                color = if (isLiveDraft) CyanPulse else ElectricIndigo,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    LivePulseIndicator(
                        color = when {
                            isLiveDraft -> CyanPulse
                            isOnline -> EmeraldOnline
                            else -> TextMuted
                        },
                        isPulsing = isLiveDraft || isOnline,
                        size = 6.dp
                    )
                }

                if (isLiveDraft) {
                    Surface(
                        color = CyanPulseMuted,
                        shape = KalyxShapes.extraSmall
                    ) {
                        Text(
                            text = "LIVE",
                            style = KalyxMono.LiveBadge,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                } else if (unreadCount > 0) {
                    Surface(
                        color = ElectricIndigo,
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                            style = KalyxMono.Timestamp.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                } else if (timestamp > 0L) {
                    Text(
                        text = formatTileTime(timestamp),
                        style = KalyxMono.Timestamp
                    )
                }
            }

            // Bottom Block: Name, Handle, Preview
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayName,
                        style = KalyxTypography.titleMedium.copy(
                            fontSize = if (isFeatured) 17.sp else 15.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isFeatured) {
                        Text(
                            text = "@$username",
                            style = KalyxMono.Handle.copy(color = TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = if (isLiveDraft) "Typing live: $preview" else preview,
                    style = KalyxTypography.bodyMedium.copy(
                        color = if (isLiveDraft) CyanPulse else TextSecondary
                    ),
                    maxLines = if (isFeatured) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatTileTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
