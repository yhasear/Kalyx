package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsSheet(
    blockScreenshots: Boolean,
    appLockEnabled: Boolean,
    onToggleScreenshots: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Privacy & Security",
                style = KalyxTypography.titleMedium.copy(color = TextPrimary)
            )

            PrivacyToggleRow(
                icon = Icons.Rounded.ScreenshotMonitor,
                title = "Block Screenshots",
                subtitle = "Hides Kalyx in recents & prevents captures (FLAG_SECURE)",
                checked = blockScreenshots,
                onCheckedChange = onToggleScreenshots
            )

            PrivacyToggleRow(
                icon = Icons.Rounded.Lock,
                title = "App Lock",
                subtitle = "Require biometrics or device PIN when reopening",
                checked = appLockEnabled,
                onCheckedChange = onToggleAppLock
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PrivacyToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = ObsidianBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) CyanPulse else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = KalyxTypography.bodyLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                )
                Text(
                    text = subtitle,
                    style = KalyxMono.Timestamp.copy(color = TextMuted)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBackground,
                    checkedTrackColor = CyanPulse,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceGraphite,
                    uncheckedBorderColor = HairlineBorder
                )
            )
        }
    }
}
