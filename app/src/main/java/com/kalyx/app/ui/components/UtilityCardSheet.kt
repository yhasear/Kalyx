package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UtilityCardSheet(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>) -> Unit,
    onCreateChecklist: (title: String, items: List<String>) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Poll, 1 = Checklist
    var title by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf(listOf("", "")) }

    val canSubmit = if (mode == 0) {
        title.isNotBlank() && entries.count { it.isNotBlank() } >= 2
    } else {
        entries.any { it.isNotBlank() }
    }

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
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode Switcher
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = if (mode == 0) ElectricIndigoMuted else SurfaceGraphite,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        HairlineStrokeWidth,
                        if (mode == 0) ElectricIndigo else HairlineBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { mode = 0 }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Poll,
                            contentDescription = null,
                            tint = if (mode == 0) ElectricIndigo else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Poll",
                            style = KalyxTypography.labelMedium.copy(
                                color = if (mode == 0) TextPrimary else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Surface(
                    color = if (mode == 1) CyanPulseMuted else SurfaceGraphite,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        HairlineStrokeWidth,
                        if (mode == 1) CyanPulse else HairlineBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { mode = 1 }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckBox,
                            contentDescription = null,
                            tint = if (mode == 1) CyanPulse else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Checklist",
                            style = KalyxTypography.labelMedium.copy(
                                color = if (mode == 1) TextPrimary else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        text = if (mode == 0) "Ask a question..." else "Checklist title...",
                        style = KalyxTypography.bodyMedium.copy(color = TextMuted)
                    )
                },
                singleLine = true,
                textStyle = KalyxTypography.bodyLarge,
                shape = InputBarShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceGraphite,
                    unfocusedContainerColor = ObsidianBackground,
                    focusedBorderColor = if (mode == 0) ElectricIndigo else CyanPulse,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )

            entries.forEachIndexed { index, value ->
                OutlinedTextField(
                    value = value,
                    onValueChange = { next ->
                        entries = entries.toMutableList().also { it[index] = next }
                    },
                    placeholder = {
                        Text(
                            text = if (mode == 0) "Option ${index + 1}" else "Item ${index + 1}",
                            style = KalyxTypography.bodyMedium.copy(color = TextMuted)
                        )
                    },
                    singleLine = true,
                    textStyle = KalyxTypography.bodyMedium.copy(color = TextPrimary),
                    shape = InputBarShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceGraphite,
                        unfocusedContainerColor = ObsidianBackground,
                        focusedBorderColor = if (mode == 0) ElectricIndigo else CyanPulse,
                        unfocusedBorderColor = HairlineBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val maxEntries = if (mode == 0) 5 else 8
            if (entries.size < maxEntries) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { entries = entries + "" }
                        .padding(vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (mode == 0) "Add option" else "Add item",
                        style = KalyxTypography.labelMedium.copy(color = TextSecondary)
                    )
                }
            }

            Button(
                onClick = {
                    val cleaned = entries.map { it.trim() }.filter { it.isNotEmpty() }
                    if (mode == 0) {
                        onCreatePoll(title.trim(), cleaned)
                    } else {
                        onCreateChecklist(title.trim().ifEmpty { "Checklist" }, cleaned)
                    }
                    onDismiss()
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == 0) ElectricIndigo else CyanPulse,
                    contentColor = ObsidianBackground,
                    disabledContainerColor = SurfaceGraphite,
                    disabledContentColor = TextMuted
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = if (mode == 0) "Send Poll" else "Send Checklist",
                    style = KalyxTypography.labelLarge.copy(
                        color = if (canSubmit) {
                            if (mode == 0) TextPrimary else ObsidianBackground
                        } else TextMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
