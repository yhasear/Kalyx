package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.*

private enum class PinDialogTarget {
    PRIMARY,
    DECOY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsSheet(
    blockScreenshots: Boolean,
    appLockEnabled: Boolean,
    hasPrimaryPin: Boolean,
    hasDecoyPin: Boolean,
    onToggleScreenshots: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onSetPrimaryPin: (String) -> Unit,
    onSetDecoyPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activePinDialog by remember { mutableStateOf<PinDialogTarget?>(null) }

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
                subtitle = "Require biometrics or PIN when reopening",
                checked = appLockEnabled,
                onCheckedChange = onToggleAppLock
            )

            PrivacyActionRow(
                icon = Icons.Rounded.Pin,
                title = "Primary PIN",
                subtitle = if (hasPrimaryPin) "Configured · unlocks your real chats" else "Optional fallback alongside biometrics",
                statusLabel = if (hasPrimaryPin) "Set" else "Off",
                isActive = hasPrimaryPin,
                onClick = { activePinDialog = PinDialogTarget.PRIMARY }
            )

            PrivacyActionRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Decoy PIN",
                subtitle = if (hasDecoyPin) "Configured · opens offline Notes scratchpad" else "Unlock a harmless workspace under pressure",
                statusLabel = if (hasDecoyPin) "Set" else "Off",
                isActive = hasDecoyPin,
                onClick = { activePinDialog = PinDialogTarget.DECOY }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    activePinDialog?.let { target ->
        val isPrimary = target == PinDialogTarget.PRIMARY
        val alreadySet = if (isPrimary) hasPrimaryPin else hasDecoyPin
        PinSetupDialog(
            title = if (isPrimary) "Primary PIN" else "Decoy PIN",
            subtitle = if (isPrimary) {
                "Enter a 4–8 digit PIN to unlock Kalyx."
            } else {
                "Enter a different 4–8 digit PIN to open the decoy scratchpad."
            },
            showClear = alreadySet,
            onSave = { pin ->
                if (isPrimary) onSetPrimaryPin(pin) else onSetDecoyPin(pin)
                activePinDialog = null
            },
            onClear = {
                if (isPrimary) onSetPrimaryPin("") else onSetDecoyPin("")
                activePinDialog = null
            },
            onDismiss = { activePinDialog = null }
        )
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

@Composable
private fun PrivacyActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusLabel: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                tint = if (isActive) CyanPulse else TextSecondary,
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
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    HairlineStrokeWidth,
                    if (isActive) CyanPulse else HairlineBorder
                )
            ) {
                Text(
                    text = statusLabel,
                    style = KalyxMono.Timestamp.copy(
                        color = if (isActive) CyanPulse else TextSecondary
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun PinSetupDialog(
    title: String,
    subtitle: String,
    showClear: Boolean,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCarbon,
        titleContentColor = TextPrimary,
        shape = BentoTileShape,
        title = {
            Text(text = title, style = KalyxTypography.titleMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = KalyxTypography.bodyMedium.copy(color = TextSecondary)
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { value ->
                        pinInput = value.filter { it.isDigit() }.take(8)
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "4–8 digits",
                            style = KalyxMono.Timestamp.copy(color = TextMuted)
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceGraphite,
                        unfocusedContainerColor = SurfaceGraphite,
                        focusedBorderColor = CyanPulse,
                        unfocusedBorderColor = HairlineBorder,
                        cursorColor = CyanPulse
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pinInput) },
                enabled = pinInput.length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Save", color = TextPrimary)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showClear) {
                    TextButton(onClick = onClear) {
                        Text("Clear", color = ErrorRose)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}
