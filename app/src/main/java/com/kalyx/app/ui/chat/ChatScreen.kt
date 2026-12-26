package com.kalyx.app.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kalyx.app.data.repository.LiveAudioManager
import com.kalyx.app.ui.components.DisappearingTimerSheet
import com.kalyx.app.ui.components.EditorialMessageRow
import com.kalyx.app.ui.components.EditorialUtilityCard
import com.kalyx.app.ui.components.InChatSearchBar
import com.kalyx.app.ui.components.LiveAudioBar
import com.kalyx.app.ui.components.LivePulseIndicator
import com.kalyx.app.ui.components.MessageActionSheet
import com.kalyx.app.ui.components.PinnedMessageBar
import com.kalyx.app.ui.components.ThreadBranchSection
import com.kalyx.app.ui.components.UtilityCardSheet
import com.kalyx.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ChatScreen(
    chatId: String,
    peerUid: String,
    peerName: String,
    peerUsername: String,
    onBack: () -> Unit
) {
    val vm: ChatViewModel = viewModel(
        key = chatId,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatViewModel(
                    chatId = chatId,
                    peerUid = peerUid,
                    peerName = peerName,
                    peerUsername = peerUsername
                ) as T
            }
        }
    )

    val state by vm.uiState.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val peerIsLive = state.peerLiveDraft.active && state.peerLiveDraft.draft.isNotBlank()

    // Phase 4 — Step 1: WebRTC Live Audio Manager + Runtime Mic Permission
    val context = LocalContext.current
    val audioManager = remember(chatId) {
        LiveAudioManager(
            context = context.applicationContext,
            chatId = chatId,
            currentUid = vm.currentUid,
            currentName = state.currentUser?.displayName ?: "You"
        )
    }
    DisposableEffect(audioManager) {
        onDispose { audioManager.release() }
    }
    val audioState by audioManager.state.collectAsState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) audioManager.startOrJoin()
    }

    val startLiveAudio: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            audioManager.startOrJoin()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Group messages into top-level timeline & inline sub-threads
    val allRootMessages = remember(state.messages) {
        state.messages.filter { it.parentThreadId == null }
    }
    val threadsByRoot = remember(state.messages) {
        state.messages
            .filter { it.parentThreadId != null }
            .groupBy { it.parentThreadId!! }
    }

    // Client-side search filtering (zero extra Firestore reads)
    val rootMessages = remember(allRootMessages, state.searchQuery) {
        val q = state.searchQuery.trim()
        if (q.isEmpty()) {
            allRootMessages
        } else {
            allRootMessages.filter { msg ->
                !msg.deleted && msg.text.contains(q, ignoreCase = true)
            }
        }
    }

    // Pinned messages banner state
    val pinnedMessages = remember(state.messages) {
        state.messages.filter { it.pinned && !it.deleted }
    }
    val latestPinned = pinnedMessages.lastOrNull()

    // Auto-scroll to latest root message or live stream (skip while searching)
    LaunchedEffect(rootMessages.size, peerIsLive, state.isSearchOpen) {
        if (!state.isSearchOpen) {
            val total = rootMessages.size + if (peerIsLive) 1 else 0
            if (total > 0) {
                listState.animateScrollToItem(total - 1)
            }
        }
    }

    val livePillBg by animateColorAsState(
        targetValue = if (state.isLiveModeEnabled) CyanPulseMuted else SurfaceGraphite,
        animationSpec = KalyxMotion.snappySpring(),
        label = "livePillBg"
    )
    val livePillBorder by animateColorAsState(
        targetValue = if (state.isLiveModeEnabled) CyanPulse else HairlineBorder,
        animationSpec = KalyxMotion.snappySpring(),
        label = "livePillBorder"
    )

    Scaffold(
        containerColor = ObsidianBackground,
        modifier = Modifier.imePadding(),
        topBar = {
            Surface(
                color = ObsidianBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = peerName,
                                    style = KalyxTypography.titleMedium
                                )
                                LivePulseIndicator(
                                    color = when {
                                        audioState.active || audioState.peerActive -> CyanPulse
                                        peerIsLive -> CyanPulse
                                        state.isPeerOnline -> EmeraldOnline
                                        else -> TextMuted
                                    },
                                    isPulsing = audioState.active || audioState.peerActive || peerIsLive || state.isPeerOnline,
                                    size = 5.dp
                                )
                            }
                            val statusText = when {
                                audioState.active && audioState.isConnected -> "live audio connected"
                                audioState.active -> "connecting live audio…"
                                audioState.peerActive -> "live audio active"
                                peerIsLive -> "typing live…"
                                state.isPeerOnline -> "online"
                                state.peerLastSeen > 0L -> formatLastSeen(state.peerLastSeen)
                                else -> "@$peerUsername"
                            }
                            Text(
                                text = statusText,
                                style = KalyxMono.Handle.copy(
                                    color = when {
                                        audioState.active || audioState.peerActive || peerIsLive -> CyanPulse
                                        state.isPeerOnline -> EmeraldOnline
                                        else -> TextMuted
                                    }
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // In-chat search toggle
                        IconButton(onClick = vm::toggleSearch) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search chat",
                                tint = if (state.isSearchOpen) CyanPulse else TextSecondary
                            )
                        }

                        // Disappearing messages timer toggle
                        IconButton(onClick = vm::openTimerSheet) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Disappearing messages",
                                tint = if (state.disappearDurationMs != null) CyanPulse else TextSecondary
                            )
                        }

                        // Live Audio (WebRTC walkie-talkie) toggle
                        IconButton(
                            onClick = {
                                if (audioState.active) audioManager.stop() else startLiveAudio()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Live Audio",
                                tint = if (audioState.active || audioState.peerActive) CyanPulse else TextSecondary
                            )
                        }

                        // Live Mode Keystroke Streaming Toggle
                        Surface(
                            color = livePillBg,
                            shape = KalyxShapes.small,
                            border = BorderStroke(HairlineStrokeWidth, livePillBorder),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable { vm.toggleLiveMode() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Live Mode",
                                    tint = if (state.isLiveModeEnabled) CyanPulse else TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "LIVE",
                                    style = KalyxMono.LiveBadge.copy(
                                        color = if (state.isLiveModeEnabled) CyanPulse else TextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)

                    // Live Audio Waveform Control Pill
                    LiveAudioBar(
                        audioState = audioState,
                        peerName = peerName,
                        onJoin = startLiveAudio,
                        onToggleMute = audioManager::toggleMute,
                        onToggleSpeaker = audioManager::toggleSpeaker,
                        onEnd = audioManager::stop
                    )

                    InChatSearchBar(
                        visible = state.isSearchOpen,
                        query = state.searchQuery,
                        resultCount = rootMessages.size,
                        onQueryChange = vm::onSearchQueryChange,
                        onClose = vm::toggleSearch
                    )

                    if (latestPinned != null && !state.isSearchOpen) {
                        PinnedMessageBar(
                            senderLabel = if (latestPinned.senderId == vm.currentUid) "You" else peerName,
                            previewText = latestPinned.text,
                            pinnedCount = pinnedMessages.size,
                            onClick = {
                                val targetRootId = latestPinned.parentThreadId ?: latestPinned.id
                                val targetIndex = allRootMessages.indexOfFirst { it.id == targetRootId }
                                if (targetIndex >= 0) {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(targetIndex)
                                    }
                                }
                            },
                            onUnpin = { vm.togglePinMessage(latestPinned) }
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = ObsidianBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)

                    // Inline Reply / Thread / Edit context bar
                    val ctxMsg = state.editingMessage ?: state.threadParent ?: state.replyingTo
                    if (ctxMsg != null) {
                        val accentColor = when {
                            state.editingMessage != null || state.threadParent != null -> CyanPulse
                            else -> ElectricIndigo
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceCarbon)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(28.dp)
                                    .background(accentColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        state.editingMessage != null -> "Editing message"
                                        state.threadParent != null -> "Replying in thread · ${ctxMsg.senderName}"
                                        else -> "Replying to ${ctxMsg.senderName}"
                                    },
                                    style = KalyxMono.Timestamp.copy(color = accentColor)
                                )
                                Text(
                                    text = ctxMsg.text,
                                    style = KalyxTypography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = vm::cancelComposerContext,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = vm::openUtilitySheet,
                            modifier = Modifier
                                .size(44.dp)
                                .background(color = SurfaceGraphite, shape = CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create poll or checklist",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        OutlinedTextField(
                            value = state.inputText,
                            onValueChange = vm::onInputChange,
                            placeholder = {
                                Text(
                                    text = when {
                                        state.editingMessage != null -> "Edit message..."
                                        state.threadParent != null -> "Reply in thread..."
                                        state.isLiveModeEnabled -> "Streaming live keystrokes..."
                                        else -> "Write a message..."
                                    },
                                    style = KalyxTypography.bodyMedium.copy(
                                        color = if (state.isLiveModeEnabled) CyanPulse.copy(alpha = 0.7f) else TextMuted
                                    )
                                )
                            },
                            textStyle = KalyxTypography.bodyLarge,
                            maxLines = 4,
                            shape = InputBarShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceGraphite,
                                unfocusedContainerColor = SurfaceCarbon,
                                focusedBorderColor = when {
                                    state.editingMessage != null ||
                                        state.threadParent != null ||
                                        state.isLiveModeEnabled -> CyanPulse
                                    else -> ElectricIndigo
                                },
                                unfocusedBorderColor = HairlineBorder,
                                cursorColor = if (state.isLiveModeEnabled || state.threadParent != null) CyanPulse else ElectricIndigo
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = vm::sendMessage,
                            enabled = state.inputText.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (state.inputText.isNotBlank()) ElectricIndigo else SurfaceGraphite,
                                    shape = CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (state.editingMessage != null) "Save edit" else "Send",
                                tint = if (state.inputText.isNotBlank()) TextPrimary else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            itemsIndexed(
                items = rootMessages,
                key = { _, msg -> msg.id }
            ) { index, msg ->
                val prev = rootMessages.getOrNull(index - 1)
                val showHeader = prev == null || prev.senderId != msg.senderId ||
                    (msg.timestamp - prev.timestamp > 5 * 60 * 1000L)
                val replies = threadsByRoot[msg.id].orEmpty()

                if (!msg.deleted && (msg.type == "POLL" || msg.type == "CHECKLIST")) {
                    EditorialUtilityCard(
                        message = msg,
                        currentUid = vm.currentUid,
                        isSelf = msg.senderId == vm.currentUid,
                        onVotePoll = { idx -> vm.votePoll(msg, idx) },
                        onToggleChecklist = { idx, done -> vm.toggleChecklistItem(msg, idx, done) },
                        onLongPress = { vm.selectMessage(msg) }
                    )
                } else {
                    EditorialMessageRow(
                        senderName = msg.senderName,
                        text = msg.text,
                        timestamp = msg.timestamp,
                        isSelf = msg.senderId == vm.currentUid,
                        showHeader = showHeader,
                        replyToSender = msg.replyToSender,
                        replyToPreview = msg.replyToPreview,
                        reactions = msg.reactions,
                        currentUid = vm.currentUid,
                        editedAt = msg.editedAt,
                        deleted = msg.deleted,
                        isBookmarked = state.bookmarkedIds.contains(msg.id),
                        isRead = msg.readBy.contains(peerUid),
                        hasExpiry = msg.expiresAt != null,
                        onSwipeReply = { vm.startReply(msg) },
                        onSwipeThread = { vm.startThreadReply(msg) },
                        onLongPress = { vm.selectMessage(msg) },
                        onReactionTap = { emoji -> vm.toggleReaction(msg, emoji) }
                    )
                }

                ThreadBranchSection(
                    replies = replies,
                    isExpanded = state.expandedThreadIds.contains(msg.id),
                    currentUid = vm.currentUid,
                    bookmarkedIds = state.bookmarkedIds,
                    onToggleExpand = { vm.toggleThreadExpanded(msg.id) },
                    onReplyInThread = { vm.startThreadReply(msg) },
                    onLongPressReply = { reply -> vm.selectMessage(reply) },
                    onReactionTap = { reply, emoji -> vm.toggleReaction(reply, emoji) }
                )
            }

            if (peerIsLive && !state.isSearchOpen) {
                item(key = "peer_live_draft") {
                    EditorialMessageRow(
                        senderName = peerName,
                        text = state.peerLiveDraft.draft,
                        timestamp = state.peerLiveDraft.updatedAt,
                        isSelf = false,
                        showHeader = true,
                        isLiveDraft = true
                    )
                }
            }
        }
    }

    // Long-press context sheet
    state.selectedMessage?.let { msg ->
        MessageActionSheet(
            message = msg,
            currentUid = vm.currentUid,
            isBookmarked = state.bookmarkedIds.contains(msg.id),
            canStartThread = msg.parentThreadId == null,
            onDismiss = vm::dismissSheet,
            onReact = { emoji -> vm.toggleReaction(msg, emoji) },
            onReply = { vm.startReply(msg) },
            onReplyInThread = { vm.startThreadReply(msg) },
            onTogglePin = { vm.togglePinMessage(msg) },
            onEdit = { vm.startEdit(msg) },
            onToggleBookmark = { vm.toggleBookmark(msg) },
            onDeleteForBoth = { vm.deleteForBoth(msg) }
        )
    }

    // Utility card creator sheet (Polls & Checklists)
    if (state.showUtilitySheet) {
        UtilityCardSheet(
            onDismiss = vm::dismissUtilitySheet,
            onCreatePoll = vm::sendPoll,
            onCreateChecklist = vm::sendChecklist
        )
    }

    // Disappearing messages timer sheet
    if (state.showTimerSheet) {
        DisappearingTimerSheet(
            currentDurationMs = state.disappearDurationMs,
            onSelect = vm::setDisappearDuration,
            onDismiss = vm::dismissTimerSheet
        )
    }
}

private fun formatLastSeen(millis: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
            "last seen ${timeFmt.format(then.time)}"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 ->
            "last seen yesterday ${timeFmt.format(then.time)}"
        else ->
            "last seen ${dateFmt.format(then.time)}"
    }
}
