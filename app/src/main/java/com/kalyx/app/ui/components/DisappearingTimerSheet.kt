package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.*

data class DisappearOption(
    val label: String,
    val description: String,
    val durationMs: Long?
)

val DisappearOptions = listOf(
    DisappearOption("Off", "Messages stay in this chat", null),
    DisappearOption("1 minute", "Vanish 60s after sending", 60_000L),
    DisappearOption("1 hour", "Vanish 1 hour after sending", 60 * 60_000L),
    DisappearOption("24 hours", "Vanish 24 hours after sending", 24 * 60 * 60_000L)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisappearingTimerSheet(
    currentDurationMs: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = CyanPulse,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Disappearing messages",
                    style = KalyxTypography.titleMedium
                )
            }

            Text(
                text = "Applies to new messages sent while active. Stored client-side and auto-hidden after expiry.",
                style = KalyxTypography.bodyMedium.copy(color = TextMuted)
            )

            Spacer(modifier = Modifier.height(4.dp))

            DisappearOptions.forEach { option ->
                val selected = option.durationMs == currentDurationMs
                Surface(
                    color = if (selected) CyanPulseMuted else SurfaceGraphite,
                    shape = KalyxShapes.small,
                    border = BorderStroke(
                        HairlineStrokeWidth,
                        if (selected) CyanPulse else HairlineBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(option.durationMs)
                            onDismiss()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = KalyxTypography.bodyLarge.copy(
                                    color = if (selected) CyanPulse else TextPrimary
                                )
                            )
                            Text(
                                text = option.description,
                                style = KalyxMono.Timestamp.copy(color = TextMuted)
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = CyanPulse,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
