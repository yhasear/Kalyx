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
import androidx.compose.material.icons.rounded.DoneAll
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
import androidx.compose.ui.text.font.FontWeight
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

    val horizontalAlign = if (isSelf) Alignment.End else Alignment.Start
    val showCoralEdge = isLiveDraft || (isSelf && isRead && !deleted)

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Swipe-right reply indicator
        if (animatedOffset > 12f && !isLiveDraft && !deleted) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = "Reply",
                tint = SignalCoral.copy(alpha = (animatedOffset / 96f).coerceIn(0f, 1f)),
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
                tint = SignalCoral.copy(alpha = (-animatedOffset / 96f).coerceIn(0f, 1f)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .size(18.dp)
            )
        }

        Column(
            horizontalAlignment = horizontalAlign,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffset.roundToInt(), 0) }
                .padding(
                    top = if (showHeader) 10.dp else 3.dp,
                    bottom = 2.dp
                )
        ) {
            if (deleted) {
                DeletedSignalCard(
                    modifier = Modifier.widthIn(max = 280.dp)
                )
            } else {
                Surface(
                    color = if (isLiveDraft) SignalCoralSoft else CardSlate,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isLiveDraft) SignalCoralBorder else CardSlateBorder
                    ),
                    modifier = Modifier
                        .widthIn(max = 285.dp)
                        .then(
                            if (!isLiveDraft) {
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
                ) {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = horizontalAlign
                        ) {
                            // Inline quote-reply reference
                            if (!replyToPreview.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(bottom = 6.dp)
                                        .height(IntrinsicSize.Min)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .fillMaxHeight()
                                            .background(CardMutedText)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${replyToSender ?: "Message"}: $replyToPreview",
                                        style = KalyxTypography.bodyMedium.copy(
                                            color = TextSecondary,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(KalyxMotion.smoothSpring())
                            ) {
                                Text(
                                    text = if (isLiveDraft) "$text▍" else text,
                                    style = KalyxTypography.bodyLarge.copy(
                                        color = if (isLiveDraft) SignalCoral else TextPrimary
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(5.dp))

                            // Metadata footer inside card (matches mockup)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isBookmarked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = "Saved in Vault",
                                        tint = SignalCoral,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                if (hasExpiry) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "Disappearing message",
                                        tint = CardMutedText,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                if (editedAt != null) {
                                    Text(
                                        text = "edited",
                                        style = KalyxMono.Timestamp.copy(
                                            color = CardMutedText,
                                            fontSize = 10.sp
                                        )
                                    )
                                }

                                if (isLiveDraft) {
                                    Text(
                                        text = "LIVE",
                                        style = KalyxMono.LiveBadge.copy(
                                            color = SignalCoral,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                } else if (isSelf) {
                                    if (isRead) {
                                        Text(
                                            text = "READ",
                                            style = KalyxMono.Timestamp.copy(
                                                color = TextSecondary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 0.6.sp
                                            )
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.DoneAll,
                                            contentDescription = "Sent",
                                            tint = CardMutedText,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = formatEditorialTime(timestamp),
                                        style = KalyxMono.Timestamp.copy(
                                            color = CardMutedText,
                                            fontSize = 11.sp
                                        )
                                    )
                                } else {
                                    Text(
                                        text = if (showHeader) {
                                            "${formatEditorialTime(timestamp)} $senderName"
                                        } else {
                                            formatEditorialTime(timestamp)
                                        },
                                        style = KalyxMono.Timestamp.copy(
                                            color = CardMutedText,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }
                        }

                        // Right Signal Coral accent stripe on read outgoing / live cards
                        if (showCoralEdge) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(SignalCoral)
                            )
                        }
                    }
                }

                // Reaction pills aligned under card
                val nonEmptyReactions = reactions.filter { it.value.isNotEmpty() }
                if (nonEmptyReactions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(
                            space = 6.dp,
                            alignment = if (isSelf) Alignment.End else Alignment.Start
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 5.dp)
                    ) {
                        nonEmptyReactions.forEach { (emoji, uids) ->
                            val mine = uids.contains(currentUid)
                            Surface(
                                color = if (mine) SignalCoralSoft else CardSlate,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (mine) SignalCoralBorder else CardSlateBorder
                                ),
                                modifier = Modifier.clickable { onReactionTap(emoji) }
                            ) {
                                Text(
                                    text = "$emoji ${uids.size}",
                                    style = KalyxMono.Timestamp.copy(
                                        color = if (mine) TextPrimary else TextSecondary,
                                        fontSize = 11.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatEditorialTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
