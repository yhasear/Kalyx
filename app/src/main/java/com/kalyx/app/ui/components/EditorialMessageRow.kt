package com.kalyx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun EditorialMessageRow(
    senderName: String,
    text: String,
    timestamp: Long,
    isSelf: Boolean,
    showHeader: Boolean,
    isLiveDraft: Boolean = false,
    replyToSender: String? = null,
    replyToPreview: String? = null,
    reactions: Map<String, List<String>> = emptyMap(),
    currentUid: String = "",
    editedAt: Long? = null,
    deleted: Boolean = false,
    isBookmarked: Boolean = false,
    isRead: Boolean = false,
    hasExpiry: Boolean = false,
    onSwipeReply: () -> Unit = {},
    onSwipeThread: (() -> Unit)? = null,
    onLongPress: () -> Unit = {},
    onReactionTap: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }
    val animatedOffset by animateFloatAsState(
        targetValue = dragOffset,
        animationSpec = KalyxMotion.snappySpring(),
        label = "swipeReplyOffset"
    )

    val barColor = when {
        isLiveDraft -> EditorialBarLive
        deleted -> TextMuted.copy(alpha = 0.4f)
        isSelf -> EditorialBarSelf
        else -> CyanPulse
    }

    val horizontalAlign = if (isSelf) Alignment.End else Alignment.Start
    val textAlign = if (isSelf) TextAlign.End else TextAlign.Start

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Swipe-right reply indicator
        if (animatedOffset > 12f && !isLiveDraft && !deleted) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = "Reply",
                tint = ElectricIndigo.copy(alpha = (animatedOffset / 96f).coerceIn(0f, 1f)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
                    .size(18.dp)
            )
        }

        // Swipe-left thread reply indicator
        if (animatedOffset < -12f && onSwipeThread != null && !isLiveDraft && !deleted) {
            Icon(
                imageVector = Icons.Rounded.SubdirectoryArrowRight,
                contentDescription = "Reply in thread",
                tint = CyanPulse.copy(alpha = (-animatedOffset / 96f).coerceIn(0f, 1f)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .size(18.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffset.roundToInt(), 0) }
                .then(
                    if (!isLiveDraft && !deleted) {
                        Modifier
                            .pointerInput(onSwipeThread != null) {
                                val minDrag = if (onSwipeThread != null) -110f else 0f
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        when {
                                            dragOffset >= 84f -> onSwipeReply()
                                            dragOffset <= -84f && onSwipeThread != null -> onSwipeThread()
                                        }
                                        dragOffset = 0f
                                        triggered = false
                                    },
                                    onDragCancel = {
                                        dragOffset = 0f
                                        triggered = false
                                    },
                                    onHorizontalDrag = { _, delta ->
                                        val next = (dragOffset + delta).coerceIn(minDrag, 110f)
                                        dragOffset = next
                                        if ((next >= 84f || next <= -84f) && !triggered) {
                                            triggered = true
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPress()
                                }
                            )
                    } else Modifier
                )
                .padding(
                    top = if (showHeader) 16.dp else 4.dp,
                    bottom = 2.dp
                ),
            contentAlignment = if (isSelf) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .height(IntrinsicSize.Min),
                horizontalArrangement = if (isSelf) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Top
            ) {
                // Left Cyan hairline for Peer messages
                if (!isSelf) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(barColor)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(
                    horizontalAlignment = horizontalAlign,
                    modifier = Modifier.padding(vertical = 1.dp)
                ) {
                    if (showHeader) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.padding(bottom = 3.dp)
                        ) {
                            if (isSelf && !isLiveDraft && !deleted) {
                                Text(
                                    text = if (isRead) "READ" else "SENT",
                                    style = KalyxMono.Timestamp.copy(
                                        color = if (isRead) CyanPulse else TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = if (isRead) FontWeight.Medium else FontWeight.Normal
                                    )
                                )
                            }
                            if (isBookmarked && !deleted) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = "Saved in Vault",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            if (hasExpiry && !deleted) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Disappearing message",
                                    tint = TextMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            if (editedAt != null && !deleted) {
                                Text(
                                    text = "edited",
                                    style = KalyxMono.Timestamp.copy(color = TextMuted)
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
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = formatEditorialTime(timestamp),
                                    style = KalyxMono.Timestamp
                                )
                            }
                            Text(
                                text = if (isSelf) "YOU" else senderName.uppercase(),
                                style = KalyxMono.LiveBadge.copy(
                                    color = when {
                                        isLiveDraft -> CyanPulse
                                        isSelf -> ElectricIndigo
                                        else -> CyanPulse.copy(alpha = 0.9f)
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp
                                )
                            )
                        }
                    }

                    // Inline quote-reply reference
                    if (!deleted && !replyToPreview.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .padding(bottom = 5.dp)
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isSelf) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(TextMuted.copy(alpha = 0.6f))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "${replyToSender ?: "Message"}: $replyToPreview",
                                style = KalyxTypography.bodyMedium.copy(
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    textAlign = textAlign
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isSelf) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(TextMuted.copy(alpha = 0.6f))
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(KalyxMotion.smoothSpring())
                    ) {
                        Text(
                            text = when {
                                deleted -> "Message deleted"
                                isLiveDraft -> "$text▍"
                                else -> text
                            },
                            textAlign = textAlign,
                            style = KalyxTypography.bodyLarge.copy(
                                color = when {
                                    deleted -> TextMuted
                                    isLiveDraft -> CyanPulse.copy(alpha = 0.92f)
                                    else -> TextPrimary
                                },
                                fontStyle = if (deleted) FontStyle.Italic else FontStyle.Normal
                            )
                        )
                    }

                    // Reaction pills aligned to sender's rail
                    val nonEmptyReactions = reactions.filter { it.value.isNotEmpty() }
                    if (!deleted && nonEmptyReactions.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(
                                space = 6.dp,
                                alignment = if (isSelf) Alignment.End else Alignment.Start
                            ),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            nonEmptyReactions.forEach { (emoji, uids) ->
                                val mine = uids.contains(currentUid)
                                Surface(
                                    color = if (mine) ElectricIndigoMuted else SurfaceGraphite,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        HairlineStrokeWidth,
                                        if (mine) ElectricIndigo else HairlineBorder
                                    ),
                                    modifier = Modifier.clickable { onReactionTap(emoji) }
                                ) {
                                    Text(
                                        text = "$emoji ${uids.size}",
                                        style = KalyxMono.Timestamp.copy(
                                            color = if (mine) TextPrimary else TextSecondary,
                                            fontSize = 11.sp
                                        ),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Right Electric Indigo hairline for Self messages
                if (isSelf) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(barColor)
                    )
                }
            }
        }
    }
}

private fun formatEditorialTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
