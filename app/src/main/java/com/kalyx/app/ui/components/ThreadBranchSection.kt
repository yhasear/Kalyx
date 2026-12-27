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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.data.model.Message
import com.kalyx.app.ui.theme.*

@Composable
fun ThreadBranchSection(
    replies: List<Message>,
    isExpanded: Boolean,
    currentUid: String,
    bookmarkedIds: Set<String>,
    onToggleExpand: () -> Unit,
    onReplyInThread: () -> Unit,
    onLongPressReply: (Message) -> Unit,
    onReactionTap: (Message, String) -> Unit,
    isParentSelf: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (replies.isEmpty()) return

    val guideColor = if (isParentSelf) ElectricIndigo.copy(alpha = 0.45f) else CyanPulse.copy(alpha = 0.35f)
    val accent = if (isParentSelf) ElectricIndigo else CyanPulse

    Column(
        horizontalAlignment = if (isParentSelf) Alignment.End else Alignment.Start,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (isParentSelf) 0.dp else 14.dp,
                end = if (isParentSelf) 14.dp else 0.dp,
                top = 4.dp,
                bottom = 6.dp
            )
    ) {
        // Collapsible thread pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = if (isExpanded) 6.dp else 0.dp)
        ) {
            if (isExpanded && isParentSelf) {
                Text(
                    text = "Reply",
                    style = KalyxMono.Timestamp.copy(
                        color = accent,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier
                        .clickable { onReplyInThread() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            Surface(
                color = SurfaceCarbon,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    HairlineStrokeWidth,
                    if (isExpanded) accent.copy(alpha = 0.6f) else HairlineBorder
                ),
                modifier = Modifier.clickable { onToggleExpand() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SubdirectoryArrowRight,
                        contentDescription = "Thread",
                        tint = if (isExpanded) accent else TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    val label = if (replies.size == 1) "1 reply" else "${replies.size} replies"
                    Text(
                        text = if (isExpanded) "$label · hide" else label,
                        style = KalyxMono.Timestamp.copy(
                            color = if (isExpanded) accent else TextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
            }

            if (isExpanded && !isParentSelf) {
                Text(
                    text = "Reply",
                    style = KalyxMono.Timestamp.copy(
                        color = ElectricIndigo,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier
                        .clickable { onReplyInThread() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        // Indented sub-thread messages
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(KalyxMotion.smoothSpring()) + expandVertically(KalyxMotion.snappySpring()),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                if (!isParentSelf) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(guideColor)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    replies.forEachIndexed { idx, reply ->
                        val prev = replies.getOrNull(idx - 1)
                        val showHeader = prev == null || prev.senderId != reply.senderId ||
                            (reply.timestamp - prev.timestamp > 5 * 60 * 1000L)

                        EditorialMessageRow(
                            senderName = reply.senderName,
                            text = reply.text,
                            timestamp = reply.timestamp,
                            isSelf = reply.senderId == currentUid,
                            showHeader = showHeader,
                            reactions = reply.reactions,
                            currentUid = currentUid,
                            editedAt = reply.editedAt,
                            deleted = reply.deleted,
                            isBookmarked = bookmarkedIds.contains(reply.id),
                            onLongPress = { onLongPressReply(reply) },
                            onReactionTap = { emoji -> onReactionTap(reply, emoji) }
                        )
                    }
                }

                if (isParentSelf) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(guideColor)
                    )
                }
            }
        }
    }
}
