package com.kalyx.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.kalyx.app.MainActivity
import com.kalyx.app.data.local.PrivacyPrefs
import com.kalyx.app.ui.components.ActiveCallReturnBar
import com.kalyx.app.ui.components.BentoLiveAudioPill
import com.kalyx.app.ui.components.BentoTile
import com.kalyx.app.ui.components.PrivacySettingsSheet
import com.kalyx.app.ui.theme.*

@Composable
fun HomeScreen(
    onOpenChat: (chatId: String, peerUid: String, peerName: String, peerUsername: String) -> Unit,
    onOpenVault: () -> Unit,
    onSignedOut: () -> Unit,
    vm: HomeViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val activity = context as? MainActivity
    val privacyPrefs = remember(context) { PrivacyPrefs(context) }

    var showPrivacySheet by remember { mutableStateOf(false) }
    var blockScreenshots by remember { mutableStateOf(privacyPrefs.blockScreenshots) }
    var appLockEnabled by remember { mutableStateOf(privacyPrefs.appLockEnabled) }

    Scaffold(
        containerColor = ObsidianBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = vm::openNewChatDialog,
                containerColor = ElectricIndigo,
                contentColor = TextPrimary,
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New Channel")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Minimal Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 18.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "KALYX",
                        style = KalyxTypography.headlineSmall.copy(letterSpacing = 2.sp)
                    )
                    Text(
                        text = state.currentUser?.let { "@${it.username}" } ?: "connecting...",
                        style = KalyxMono.Handle.copy(color = CyanPulse)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenVault) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmarks,
                            contentDescription = "Vault",
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = { showPrivacySheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Privacy & Security",
                            tint = if (blockScreenshots || appLockEnabled) CyanPulse else TextSecondary
                        )
                    }
                    IconButton(onClick = { vm.signOut(onSignedOut) }) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = TextSecondary
                        )
                    }
                }
            }

            // Persistent Return-to-Call pill when Live Audio is active
            ActiveCallReturnBar(
                onReturnToChat = { chatId ->
                    val item = state.items.firstOrNull { it.conversation.id == chatId }
                    if (item != null) {
                        onOpenChat(
                            chatId,
                            item.peerUid,
                            item.peerName,
                            item.peerUsername
                        )
                    }
                },
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                if (state.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 80.dp),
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
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Quiet here.", style = KalyxTypography.titleMedium)
                                Text(
                                    "Tap + to open a private channel by @username.",
                                    style = KalyxTypography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    // Bento Live-Tile Grid: First tile spans full width (featured), rest form a 2-col grid
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = state.items,
                            key = { _, item -> item.conversation.id },
                            span = { index, _ ->
                                GridItemSpan(if (index == 0) 2 else 1)
                            }
                        ) { index, item ->
                            val chatId = item.conversation.id
                            val isLive = item.liveDraft.active && item.liveDraft.draft.isNotBlank()
                            var isLiveAudioActive by remember(chatId) { mutableStateOf(false) }

                            DisposableEffect(chatId) {
                                val ref = FirebaseDatabase.getInstance()
                                    .getReference("live_audio")
                                    .child(chatId)
                                    .child("active")
                                val listener = object : ValueEventListener {
                                    override fun onDataChange(snapshot: DataSnapshot) {
                                        isLiveAudioActive = snapshot.getValue(Boolean::class.java) == true
                                    }

                                    override fun onCancelled(error: DatabaseError) = Unit
                                }
                                ref.addValueEventListener(listener)
                                onDispose { ref.removeEventListener(listener) }
                            }

                            Box {
                                BentoTile(
                                    displayName = item.peerName,
                                    username = item.peerUsername,
                                    preview = if (isLiveAudioActive) {
                                        "Live Audio active"
                                    } else if (isLive) {
                                        item.liveDraft.draft
                                    } else {
                                        item.conversation.lastMessage
                                    },
                                    timestamp = item.conversation.updatedAt,
                                    unreadCount = item.unreadCount,
                                    isOnline = item.isOnline,
                                    isLiveDraft = isLive || isLiveAudioActive,
                                    isFeatured = index == 0,
                                    onClick = {
                                        onOpenChat(
                                            chatId,
                                            item.peerUid,
                                            item.peerName,
                                            item.peerUsername
                                        )
                                    }
                                )

                                if (isLiveAudioActive) {
                                    BentoLiveAudioPill(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacySheet) {
        PrivacySettingsSheet(
            blockScreenshots = blockScreenshots,
            appLockEnabled = appLockEnabled,
            onToggleScreenshots = { enabled ->
                blockScreenshots = enabled
                if (activity != null) {
                    activity.applyScreenshotProtection(enabled)
                } else {
                    privacyPrefs.blockScreenshots = enabled
                }
            },
            onToggleAppLock = { enabled ->
                appLockEnabled = enabled
                if (activity != null) {
                    activity.setAppLockEnabled(enabled)
                } else {
                    privacyPrefs.appLockEnabled = enabled
                }
            },
            onDismiss = { showPrivacySheet = false }
        )
    }

    if (state.isNewChatDialogOpen) {
        AlertDialog(
            onDismissRequest = vm::dismissNewChatDialog,
            containerColor = SurfaceCarbon,
            titleContentColor = TextPrimary,
            shape = BentoTileShape,
            title = {
                Text("New Channel", style = KalyxTypography.headlineSmall)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter someone's unique Kalyx handle.",
                        style = KalyxTypography.bodyMedium
                    )
                    OutlinedTextField(
                        value = state.newChatHandle,
                        onValueChange = vm::onNewChatHandleChange,
                        singleLine = true,
                        placeholder = { Text("@username", style = KalyxMono.Handle.copy(color = TextMuted)) },
                        textStyle = KalyxMono.Handle.copy(color = TextPrimary, fontSize = 14.sp),
                        shape = InputBarShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SurfaceGraphite,
                            unfocusedContainerColor = SurfaceGraphite,
                            focusedBorderColor = ElectricIndigo,
                            unfocusedBorderColor = HairlineBorder,
                            cursorColor = CyanPulse
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.newChatError != null) {
                        Text(
                            text = state.newChatError!!,
                            style = KalyxTypography.bodyMedium.copy(color = ErrorRose, fontSize = 12.sp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.startNewChat(onOpenChat) },
                    enabled = !state.isCreatingChat,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo),
                    shape = InputBarShape
                ) {
                    Text(if (state.isCreatingChat) "Opening..." else "Open")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissNewChatDialog) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
