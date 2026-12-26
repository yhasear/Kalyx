package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kalyx.app.data.model.Message
import com.kalyx.app.ui.theme.*

@Composable
fun ImageMessageCard(
    message: Message,
    isSelf: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val url = message.imageUrl ?: return
    val accent = if (isSelf) ElectricIndigo else CyanPulse
    var showFullscreen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .pointerInput(message.id) {
                detectTapGestures(onLongPress = { onLongPress() })
            }
    ) {
        Text(
            text = if (isSelf) "YOU · PHOTO" else "${message.senderName.uppercase()} · PHOTO",
            style = KalyxMono.LiveBadge.copy(color = accent),
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Surface(
            color = SurfaceCarbon,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                AsyncImage(
                    model = url,
                    contentDescription = message.imageCaption ?: "Shared photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 360.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        .clickable { showFullscreen = true }
                )

                val caption = message.imageCaption
                if (!caption.isNullOrBlank()) {
                    Text(
                        text = caption,
                        style = KalyxTypography.bodyMedium.copy(color = TextPrimary),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBackground)
                    .clickable { showFullscreen = false }
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = message.imageCaption ?: "Full photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center)
                )

                IconButton(
                    onClick = { showFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(SurfaceCarbon.copy(alpha = 0.8f), RoundedCornerShape(50))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = TextPrimary
                    )
                }

                val caption = message.imageCaption
                if (!caption.isNullOrBlank()) {
                    Text(
                        text = caption,
                        style = KalyxTypography.bodyMedium.copy(color = TextPrimary),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(ObsidianBackground.copy(alpha = 0.72f))
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                }
            }
        }
    }
}
