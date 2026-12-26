package com.kalyx.app.ui.vault

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kalyx.app.data.model.VaultBookmark
import com.kalyx.app.data.model.VaultFilter
import com.kalyx.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultScreen(
    onBack: () -> Unit,
    onJumpToMessage: (
        chatId: String,
        peerUid: String,
        peerName: String,
        peerUsername: String,
        messageId: String,
        parentThreadId: String?
    ) -> Unit,
    vm: VaultViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val filtered = state.filteredItems

    Scaffold(
        containerColor = ObsidianBackground
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VAULT",
                        style = KalyxTypography.headlineSmall.copy(letterSpacing = 2.sp)
                    )
                    Text(
                        text = "${state.items.size} saved",
                        style = KalyxMono.Handle.copy(color = CyanPulse, fontSize = 12.sp)
                    )
                }
            }

            // Filter Chips Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(VaultFilter.entries) { filter ->
                    val selected = state.selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { vm.selectFilter(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = KalyxTypography.bodyMedium.copy(
                                    color = if (selected) ObsidianBackground else TextSecondary,
                                    fontSize = 13.sp
                                )
                            )
                        },
                        shape = InputBarShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanPulse,
                            containerColor = SurfaceCarbon
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = CyanPulse
                        )
                    )
                }
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CyanPulse, strokeWidth = 2.dp)
                    }
                }

                state.error != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.error.orEmpty(),
                            style = KalyxTypography.bodyMedium.copy(color = ErrorRose)
                        )
                    }
                }

                filtered.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = SurfaceCarbon,
                            shape = BentoTileShape,
                            border = BorderStroke(HairlineStrokeWidth, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (state.selectedFilter == VaultFilter.ALL) {
                                        "Your Vault is empty."
                                    } else {
                                        "No saved ${state.selectedFilter.label.lowercase()}."
                                    },
                                    style = KalyxTypography.titleMedium
                                )
                                Text(
                                    text = "Long-press any message in a chat to save it here.",
                                    style = KalyxTypography.bodyMedium
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            VaultItemCard(
                                item = item,
                                onClick = {
                                    onJumpToMessage(
                                        item.chatId,
                                        item.peerUid,
                                        item.peerName,
                                        item.peerUsername,
                                        item.messageId,
                                        item.parentThreadId
                                    )
                                },
                                onRemove = { vm.removeBookmark(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultItemCard(
    item: VaultBookmark,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val badge = when {
        item.type.equals("POLL", ignoreCase = true) -> "POLL" to Icons.Rounded.Poll
        item.type.equals("CHECKLIST", ignoreCase = true) -> "CHECKLIST" to Icons.Rounded.Checklist
        item.hasLink -> "LINK" to Icons.Rounded.Link
        else -> null
    }

    val dateLabel = if (item.savedAt > 0L) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(item.savedAt))
    } else {
        ""
    }

    Surface(
        color = SurfaceCarbon,
        shape = BentoTileShape,
        border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.peerName.ifBlank { item.senderName.ifBlank { "Channel" } },
                        style = KalyxTypography.titleMedium.copy(fontSize = 14.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.peerUsername.isNotBlank()) {
                        Text(
                            text = "@${item.peerUsername}" + if (dateLabel.isNotBlank()) " · $dateLabel" else "",
                            style = KalyxMono.Handle.copy(color = TextMuted, fontSize = 11.sp)
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkRemove,
                        contentDescription = "Remove from Vault",
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (badge != null || item.parentThreadId != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    badge?.let { (label, icon) ->
                        Surface(
                            color = SurfaceGraphite,
                            shape = InputBarShape,
                            border = BorderStroke(HairlineStrokeWidth, HairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = CyanPulse,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = label,
                                    style = KalyxMono.Handle.copy(color = CyanPulse, fontSize = 10.sp)
                                )
                            }
                        }
                    }

                    if (item.parentThreadId != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallSplit,
                                contentDescription = null,
                                tint = ElectricIndigo,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "SplitThread",
                                style = KalyxMono.Handle.copy(color = ElectricIndigo, fontSize = 10.sp)
                            )
                        }
                    }
                }
            }

            Text(
                text = item.text.ifBlank { "(No text preview)" },
                style = KalyxTypography.bodyMedium.copy(color = TextPrimary, fontSize = 14.sp),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
