package com.kalyx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

enum class ActivityKind {
    DIRECT_MESSAGE,
    GROUP_MESSAGE,
    STORY_VIEW
}

data class ActivityNotification(
    val id: String,
    val kind: ActivityKind,
    val title: String,
    val subtitle: String,
    val timestamp: Long,
    val badgeCount: Long = 0L,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationFeedSheet(
    items: List<ActivityNotification>,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCarbon,
        contentColor = TextPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineBorder) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ACTIVITY",
                        style = KalyxTypography.headlineSmall.copy(letterSpacing = 2.sp)
                    )
                    Text(
                        text = if (items.isEmpty()) "All caught up" else "${items.size} recent updates",
                        style = KalyxMono.Handle.copy(color = CyanPulse, fontSize = 11.sp)
                    )
                }

                if (items.any { it.kind != ActivityKind.STORY_VIEW }) {
                    TextButton(onClick = onMarkAllRead) {
                        Text(
                            text = "Clear all",
                            style = KalyxTypography.labelMedium.copy(color = CyanPulse)
                        )
                    }
                }
            }

            HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Quiet right now.",
                        style = KalyxTypography.titleSmall.copy(color = TextPrimary)
                    )
                    Text(
                        text = "Unread messages, group activity, and story views will show up here.",
                        style = KalyxTypography.bodySmall.copy(color = TextSecondary)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    items(items = items, key = { it.id }) { note ->
                        ActivityRow(note = note)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(note: ActivityNotification) {
    val icon: ImageVector = when (note.kind) {
        ActivityKind.DIRECT_MESSAGE -> Icons.Rounded.ChatBubbleOutline
        ActivityKind.GROUP_MESSAGE -> Icons.Rounded.Groups
        ActivityKind.STORY_VIEW -> Icons.Rounded.Visibility
    }

    val timeLabel = rememberTimeLabel(note.timestamp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BentoTileShape)
            .background(SurfaceGraphite)
            .border(1.dp, HairlineBorder, BentoTileShape)
            .clickable { note.onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(CyanPulse.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CyanPulse,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    style = KalyxTypography.titleSmall.copy(color = TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = timeLabel,
                    style = KalyxMono.Handle.copy(color = TextMuted, fontSize = 10.sp)
                )
            }
            Text(
                text = note.subtitle,
                style = KalyxTypography.bodySmall.copy(color = TextSecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (note.badgeCount > 0L) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                    .clip(CircleShape)
                    .background(CyanPulse)
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = if (note.badgeCount > 99) "99+" else note.badgeCount.toString(),
                    style = KalyxTypography.labelSmall.copy(
                        color = ObsidianBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}

private fun rememberTimeLabel(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val diff = System.currentTimeMillis() - timestamp
    val min = diff / 60_000L
    return when {
        min < 1 -> "now"
        min < 60 -> "${min}m"
        min < 1440 -> "${min / 60}h"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}
