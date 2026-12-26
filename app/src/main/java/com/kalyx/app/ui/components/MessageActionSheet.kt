package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.data.model.Message
import com.kalyx.app.ui.theme.*

private val QuickReactions = listOf("👍", "❤️", "😂", "🔥", "👀", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionSheet(
    message: Message,
    currentUid: String,
    isBookmarked: Boolean,
    canStartThread: Boolean = true,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onReplyInThread: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    onEdit: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDeleteForBoth: () -> Unit
) {
    val isSelf = message.senderId == currentUid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCarbon,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineBorder) },
        shape = BentoTileShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Emoji Reaction Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickReactions.forEach { emoji ->
                    val active = message.reactions[emoji]?.contains(currentUid) == true
                    Surface(
                        color = if (active) ElectricIndigoMuted else SurfaceGraphite,
                        shape = CircleShape,
                        border = BorderStroke(
                            HairlineStrokeWidth,
                            if (active) ElectricIndigo else HairlineBorder
                        ),
                        modifier = Modifier
                            .size(44.dp)
                            .clickable {
                                onReact(emoji)
                                onDismiss()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }

            HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)

            // Context Actions
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = "Reply",
                    onClick = {
                        onReply()
                        onDismiss()
                    }
                )
                if (canStartThread && !message.deleted) {
                    SheetActionRow(
                        icon = Icons.Rounded.SubdirectoryArrowRight,
                        label = "Reply in thread",
                        tint = CyanPulse,
                        onClick = {
                            onReplyInThread()
                            onDismiss()
                        }
                    )
                }
                if (!message.deleted) {
                    SheetActionRow(
                        icon = Icons.Rounded.PushPin,
                        label = if (message.pinned) "Unpin message" else "Pin message",
                        tint = if (message.pinned) ElectricIndigo else TextPrimary,
                        onClick = {
                            onTogglePin()
                            onDismiss()
                        }
                    )
                }
                SheetActionRow(
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isBookmarked) "Remove from Vault" else "Save to Vault",
                    tint = if (isBookmarked) CyanPulse else TextPrimary,
                    onClick = {
                        onToggleBookmark()
                        onDismiss()
                    }
                )
                if (isSelf && !message.deleted) {
                    SheetActionRow(
                        icon = Icons.Rounded.Edit,
                        label = "Edit message",
                        onClick = {
                            onEdit()
                            onDismiss()
                        }
                    )
                    SheetActionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete for both",
                        tint = ErrorRose,
                        onClick = {
                            onDeleteForBoth()
                            onDismiss()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = KalyxTypography.bodyLarge.copy(color = tint)
        )
    }
}
