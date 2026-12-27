package com.kalyx.app.ui.security

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.*

@Composable
fun DecoyWorkspaceScreen(
    onLockAgain: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember {
        context.applicationContext.getSharedPreferences("kalyx_decoy_notes", Context.MODE_PRIVATE)
    }
    var notes by remember {
        mutableStateOf(
            prefs.getString(
                "scratchpad",
                "• Groceries: coffee beans, oat milk, sourdough\n• Book to finish: Designing Data-Intensive Applications\n• Weekend: check tires & clean desk"
            ).orEmpty()
        )
    }

    Scaffold(
        containerColor = ObsidianBackground,
        topBar = {
            Surface(color = ObsidianBackground, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Notes",
                                style = KalyxTypography.titleMedium
                            )
                            Text(
                                text = "local scratchpad",
                                style = KalyxMono.Handle.copy(color = TextMuted)
                            )
                        }
                        IconButton(onClick = onLockAgain) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Lock",
                                tint = TextSecondary
                            )
                        }
                    }
                    HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = SurfaceCarbon,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        notes = it
                        prefs.edit().putString("scratchpad", it).apply()
                    },
                    textStyle = KalyxTypography.bodyLarge.copy(color = TextPrimary),
                    placeholder = {
                        Text(
                            text = "Quick offline notes...",
                            style = KalyxTypography.bodyMedium.copy(color = TextMuted)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceCarbon,
                        unfocusedContainerColor = SurfaceCarbon,
                        focusedBorderColor = HairlineBorder,
                        unfocusedBorderColor = HairlineBorder,
                        cursorColor = CyanPulse
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
