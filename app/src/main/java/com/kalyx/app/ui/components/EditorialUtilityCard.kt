package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.data.model.Message
import com.kalyx.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditorialUtilityCard(
    message: Message,
    currentUid: String,
    isSelf: Boolean,
    onVotePoll: (Int) -> Unit,
    onToggleChecklist: (Int, Boolean) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isPoll = message.type == "POLL"
    val accent = if (isPoll) ElectricIndigo else CyanPulse

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 4.dp)
            .height(IntrinsicSize.Min)
    ) {
        // 2dp Editorial Vertical Accent Bar
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(if (isSelf) EditorialBarSelf else accent)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = if (isSelf) "You" else message.senderName,
                    style = KalyxTypography.labelMedium.copy(
                        color = if (isSelf) ElectricIndigo else TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Surface(
                    color = if (isPoll) ElectricIndigoMuted else CyanPulseMuted,
                    shape = KalyxShapes.extraSmall
                ) {
                    Text(
                        text = if (isPoll) "POLL" else "CHECKLIST",
                        style = KalyxMono.LiveBadge.copy(color = accent),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = formatCardTime(message.timestamp),
                    style = KalyxMono.Timestamp
                )
            }

            Surface(
                color = SurfaceCarbon,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = message.text,
                        style = KalyxTypography.titleMedium.copy(color = TextPrimary)
                    )

                    if (isPoll) {
                        val totalVotes = message.pollVotes.values.sumOf { it.size }.coerceAtLeast(0)
                        message.pollOptions.forEachIndexed { idx, option ->
                            val voters = message.pollVotes[idx.toString()].orEmpty()
                            val myVote = voters.contains(currentUid)
                            val pct = if (totalVotes > 0) voters.size.toFloat() / totalVotes else 0f

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianBackground)
                                    .clickable { onVotePoll(idx) }
                            ) {
                                // Vote fill bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .matchParentSize()
                                        .background(
                                            if (myVote) ElectricIndigoMuted
                                            else SurfaceGraphite
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = option,
                                        style = KalyxTypography.bodyMedium.copy(
                                            color = if (myVote) TextPrimary else TextSecondary,
                                            fontWeight = if (myVote) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (totalVotes > 0) "${(pct * 100).toInt()}%" else "0%",
                                        style = KalyxMono.Timestamp.copy(
                                            color = if (myVote) ElectricIndigo else TextMuted,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (totalVotes == 1) "1 vote" else "$totalVotes votes",
                            style = KalyxMono.Timestamp.copy(color = TextMuted)
                        )
                    } else {
                        val doneCount = message.checklistItems.indices.count { idx ->
                            message.checklistDone[idx.toString()] == true
                        }
                        message.checklistItems.forEachIndexed { idx, item ->
                            val checked = message.checklistDone[idx.toString()] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleChecklist(idx, !checked) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = if (checked) "Done" else "Not done",
                                    tint = if (checked) CyanPulse else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = item,
                                    style = KalyxTypography.bodyMedium.copy(
                                        color = if (checked) TextMuted else TextPrimary,
                                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text(
                            text = "$doneCount / ${message.checklistItems.size} completed",
                            style = KalyxMono.Timestamp.copy(color = TextMuted)
                        )
                    }
                }
            }
        }
    }
}

private fun formatCardTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
