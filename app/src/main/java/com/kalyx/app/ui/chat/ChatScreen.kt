package com.kalyx.app.ui.chat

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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kalyx.app.ui.components.EditorialMessageRow
import com.kalyx.app.ui.components.LivePulseIndicator
import com.kalyx.app.ui.components.MessageActionSheet
import com.kalyx.app.ui.theme.*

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
                return ChatViewModel(chatId = chatId, peerUid = peerUid) as T
            }
        }
    )

    val state by vm.uiState.collectAsState()
    val listState = rememberLazyListState()
    val peerIsLive = state.peerLiveDraft.active && state.peerLiveDraft.draft.isNotBlank()

    // Auto-scroll to latest message or live stream
    LaunchedEffect(state.messages.size, peerIsLive) {
        val total = state.messages.size + if (peerIsLive) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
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
                                        peerIsLive -> CyanPulse
                                        state.isPeerOnline -> EmeraldOnline
                                        else -> TextMuted
                                    },
                                    isPulsing = peerIsLive || state.isPeerOnline,
                                    size = 5.dp
                                )
                            }
                            Text(
                                text = "@$peerUsername",
                                style = KalyxMono.Handle.copy(color = TextMuted)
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

                    // Inline Reply / Edit context bar
                    val ctxMsg = state.editingMessage ?: state.replyingTo
                    if (ctxMsg != null) {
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
                                    .background(if (state.editingMessage != null) CyanPulse else ElectricIndigo)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.editingMessage != null) {
                                        "Editing message"
                                    } else {
                                        "Replying to ${ctxMsg.senderName}"
                                    },
                                    style = KalyxMono.Timestamp.copy(
                                        color = if (state.editingMessage != null) CyanPulse else ElectricIndigo
                                    )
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
                        OutlinedTextField(
                            value = state.inputText,
                            onValueChange = vm::onInputChange,
                            placeholder = {
                                Text(
                                    text = when {
                                        state.editingMessage != null -> "Edit message..."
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
                                    state.editingMessage != null || state.isLiveModeEnabled -> CyanPulse
                                    else -> ElectricIndigo
                                },
                                unfocusedBorderColor = HairlineBorder,
                                cursorColor = if (state.isLiveModeEnabled) CyanPulse else ElectricIndigo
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
                items = state.messages,
                key = { _, msg -> msg.id }
            ) { index, msg ->
                val prev = state.messages.getOrNull(index - 1)
                val showHeader = prev == null || prev.senderId != msg.senderId ||
                    (msg.timestamp - prev.timestamp > 5 * 60 * 1000L)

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
                    onSwipeReply = { vm.startReply(msg) },
                    onLongPress = { vm.selectMessage(msg) },
                    onReactionTap = { emoji -> vm.toggleReaction(msg, emoji) }
                )
            }

            if (peerIsLive) {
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
            onDismiss = vm::dismissSheet,
            onReact = { emoji -> vm.toggleReaction(msg, emoji) },
            onReply = { vm.startReply(msg) },
            onEdit = { vm.startEdit(msg) },
            onToggleBookmark = { vm.toggleBookmark(msg) },
            onDeleteForBoth = { vm.deleteForBoth(msg) }
        )
    }
}
