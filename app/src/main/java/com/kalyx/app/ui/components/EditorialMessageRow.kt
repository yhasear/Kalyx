package com.kalyx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun EditorialMessageRow(
    senderName: String,
    text: String,
    timestamp: Long,
    isSelf: Boolean,
    showHeader: Boolean,
    isLiveDraft: Boolean = false,
    modifier: Modifier = Modifier
) {
    val barColor = when {
        isLiveDraft -> EditorialBarLive
        isSelf -> EditorialBarSelf
        else -> EditorialBarPeer
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = if (showHeader) 14.dp else 3.dp,
                bottom = 2.dp
            )
            .height(IntrinsicSize.Min)
    ) {
        // 2dp Editorial Vertical Accent Bar
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(barColor)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 1.dp)
        ) {
            if (showHeader) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 3.dp)
                ) {
                    Text(
                        text = if (isSelf) "You" else senderName,
                        style = KalyxTypography.labelMedium.copy(
                            color = when {
                                isLiveDraft -> CyanPulse
                                isSelf -> ElectricIndigo
                                else -> TextPrimary
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    )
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
                }
            }

            AnimatedVisibility(
                visible = true,
                enter = fadeIn(KalyxMotion.smoothSpring())
            ) {
                Text(
                    text = if (isLiveDraft) "$text▍" else text,
                    style = KalyxTypography.bodyLarge.copy(
                        color = if (isLiveDraft) CyanPulse.copy(alpha = 0.92f) else TextPrimary
                    )
                )
            }
        }
    }
}

private fun formatEditorialTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
