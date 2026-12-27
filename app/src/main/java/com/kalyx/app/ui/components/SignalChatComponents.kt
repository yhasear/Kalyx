package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.ui.theme.*

@Composable
fun LiveSignalPill(
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isActive) SignalCoralSoft else CardSlate,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) SignalCoralBorder else CardSlateBorder
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (isActive) SignalCoral else CardMutedText, CircleShape)
            )
            Text(
                text = "LIVE",
                style = KalyxMono.Timestamp.copy(
                    color = if (isActive) SignalCoral else TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            )
        }
    }
}

@Composable
fun SignalPinnedBanner(
    text: String,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardSlate,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CardSlateBorder),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Signal Coral stripe
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(SignalCoral)
            )
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pinned",
                tint = SignalCoral,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "PINNED · ",
                style = KalyxMono.Timestamp.copy(
                    color = CardMutedText,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = text,
                style = KalyxTypography.bodyMedium.copy(color = TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Unpin",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun DeletedSignalCard(modifier: Modifier = Modifier) {
    Surface(
        color = CardSlate.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CardSlateBorder),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = CardMutedText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Message deleted",
                style = KalyxTypography.bodyMedium.copy(
                    color = CardMutedText,
                    fontStyle = FontStyle.Italic
                )
            )
        }
    }
}

@Composable
fun ReplyQuoteBlock(
    senderName: String,
    preview: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(16.dp)
                .background(CardMutedText)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$senderName: $preview",
            style = KalyxTypography.bodyMedium.copy(
                color = TextSecondary,
                fontSize = 13.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ThreadTogglePill(
    replyCount: Int,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardSlate,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, CardSlateBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SubdirectoryArrowRight,
                contentDescription = null,
                tint = CardMutedText,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$replyCount ${if (replyCount == 1) "reply" else "replies"} · ${if (isExpanded) "hide" else "show"}",
                style = KalyxMono.Timestamp.copy(color = TextSecondary)
            )
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun CoralReactionPill(
    emoji: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardSlate,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CardSlateBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(text = emoji, fontSize = 12.sp)
            Text(
                text = count.toString(),
                style = KalyxMono.Timestamp.copy(color = TextPrimary)
            )
        }
    }
}

/**
 * Curved coral connector line linking a parent message to its inline reply.
 */
@Composable
fun ReplyConnectorArrow(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .width(46.dp)
            .height(34.dp)
    ) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(2f, 4f)
            cubicTo(
                w * 0.65f, 4f,
                w * 0.9f, h * 0.7f,
                w * 0.55f, h - 4f
            )
        }
        drawCircle(color = SignalCoral, radius = 3.5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(2f, 4f))
        drawPath(
            path = path,
            color = SignalCoral,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SignalInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onVoiceClick: () -> Unit,
    onAttachClick: () -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardSlate,
        shape = CircleShape,
        border = BorderStroke(1.dp, CardSlateBorder),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Circular coral-outlined + button
            Surface(
                shape = CircleShape,
                color = SignalCoralSoft,
                border = BorderStroke(1.dp, SignalCoralBorder),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "More",
                        tint = SignalCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = {
                    Text(
                        text = "Write a signal...",
                        style = KalyxTypography.bodyMedium.copy(color = CardMutedText)
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = SignalCoral,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = if (value.isNotBlank()) onSendClick else onVoiceClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (value.isNotBlank()) Icons.Rounded.Send else Icons.Rounded.GraphicEq,
                    contentDescription = if (value.isNotBlank()) "Send" else "Voice",
                    tint = if (value.isNotBlank()) SignalCoral else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onAttachClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AttachFile,
                    contentDescription = "Attach",
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
