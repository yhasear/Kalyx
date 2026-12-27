package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kalyx.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyNumberSheet(
    peerName: String,
    safetyNumber: String,
    isVerified: Boolean,
    onToggleVerified: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    val blocks = remember(safetyNumber) { safetyNumber.split(" ").filter { it.isNotBlank() } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCarbon,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = if (isVerified) EmeraldOnline.copy(alpha = 0.14f) else CyanPulseMuted,
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (isVerified) Icons.Rounded.CheckCircle else Icons.Rounded.VerifiedUser,
                    contentDescription = "Encryption Safety Number",
                    tint = if (isVerified) EmeraldOnline else CyanPulse,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Verify Safety Number",
                    style = KalyxTypography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Compare these 60 digits with $peerName in person or over Live Audio. If they match, your chat is end-to-end encrypted.",
                    style = KalyxTypography.bodyMedium.copy(color = TextSecondary),
                    textAlign = TextAlign.Center
                )
            }

            // 60-digit Safety Number Grid (4 rows x 3 blocks)
            Surface(
                color = ObsidianBackground,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    HairlineStrokeWidth,
                    if (isVerified) EmeraldOnline.copy(alpha = 0.5f) else HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    blocks.chunked(3).forEach { rowBlocks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowBlocks.forEach { block ->
                                Text(
                                    text = block,
                                    style = KalyxMono.Timestamp.copy(
                                        color = if (isVerified) EmeraldOnline else TextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 1.5.sp
                                    ),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(safetyNumber))
                        copied = true
                    },
                    shape = InputBarShape,
                    border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        color = TextPrimary
                    )
                }

                Button(
                    onClick = { onToggleVerified(!isVerified) },
                    shape = InputBarShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isVerified) SurfaceGraphite else ElectricIndigo
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isVerified) "Unverify" else "Mark Verified",
                        color = TextPrimary
                    )
                }
            }
        }
    }
}
