package com.kalyx.app.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kalyx.app.data.crypto.KalyxE2EE
import com.kalyx.app.data.local.LinkPreviewFetcher
import com.kalyx.app.data.local.MediaHelper
import com.kalyx.app.data.local.VoiceRecorder
import com.kalyx.app.data.repository.LiveAudioSession
import com.kalyx.app.ui.components.DisappearingTimerSheet
import com.kalyx.app.ui.components.EditorialMessageRow
import com.kalyx.app.ui.components.EditorialUtilityCard
import com.kalyx.app.ui.components.ImageMessageCard
import com.kalyx.app.ui.components.InChatSearchBar
import com.kalyx.app.ui.components.LinkPreviewCard
import com.kalyx.app.ui.components.LiveAudioBar
import com.kalyx.app.ui.components.LivePulseIndicator
import com.kalyx.app.ui.components.MessageActionSheet
import com.kalyx.app.ui.components.PinnedMessageBar
import com.kalyx.app.ui.components.SafetyNumberSheet
import com.kalyx.app.ui.components.ThreadBranchSection
import com.kalyx.app.ui.components.UtilityCardSheet
import com.kalyx.app.ui.components.VoiceNoteCard
import com.kalyx.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chatId: String,
    peerUid: String,
    peerName: String,
    peerUsername: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val vm: ChatViewModel = viewModel(
        key = chatId,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatViewModel(
                    appContext = context.applicationContext,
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

    // App-wide Live Audio session so leaving ChatScreen doesn't drop the call
    val audioManager = remember(chatId) {
        LiveAudioSession.getOrCreate(
            context = context,
            chatId = chatId,
            currentUid = vm.currentUid,
            currentName = state.currentUser?.displayName ?: "You",
            peerName = peerName
        )
    }
    val audioState by audioManager.state.collectAsState()

    val liveAudioPermissionLauncher = rememberLauncherForActivityResult(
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
            liveAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Async Voice Recorder
    val voiceRecorder = remember(context) { VoiceRecorder(context.applicationContext) }
    DisposableEffect(voiceRecorder) {
        onDispose { voiceRecorder.cancel() }
    }
    val isRecording by voiceRecorder.isRecording.collectAsState()
    val recordElapsedMs by voiceRecorder.elapsedMs.collectAsState()
    val liveWaveform by voiceRecorder.liveWaveform.collectAsState()

    val voiceMicPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) voiceRecorder.start(coroutineScope)
    }

    val startVoiceRecording: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            voiceRecorder.start(coroutineScope)
        } else {
            voiceMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Photo Picker + Caption Preview
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImageCaption by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingImageUri = uri
            pendingImageCaption = ""
        }
    }

    // Channel Deck sheet & Quick Composer tray
    var showChannelDeck by remember { mutableStateOf(false) }
    var showQuickTray by remember { mutableStateOf(false) }

    // Phase 5 — Step 1: E2EE Safety Number state
    var showSafetySheet by remember { mutableStateOf(false) }
    val myPublicKey = remember(context) { KalyxE2EE.getOrCreatePublicKeyBase64(context) }
    val safetyNumber = remember(myPublicKey, state.peerPublicKey) {
        if (state.peerPublicKey.isNotBlank()) {
            KalyxE2EE.computeSafetyNumber(myPublicKey, state.peerPublicKey)
        } else ""
    }
    var isPeerVerified by remember(peerUid, safetyNumber) {
        mutableStateOf(
            safetyNumber.isNotBlank() && KalyxE2EE.isPeerVerified(context, peerUid, safetyNumber)
        )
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

    // Client-side search filtering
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

    val pinnedMessages = remember(state.messages) {
        state.messages.filter { it.pinned && !it.deleted }
    }
    val latestPinned = pinnedMessages.lastOrNull()

    // Auto-scroll to latest root message (skip while searching)
    LaunchedEffect(rootMessages.size, state.isSearchOpen) {
        if (!state.isSearchOpen && rootMessages.isNotEmpty()) {
            listState.animateScrollToItem(rootMessages.size - 1)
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

                        // Tapping peer name opens the Channel Deck
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showChannelDeck = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = peerName,
                                    style = KalyxTypography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                LivePulseIndicator(
                                    color = when {
                                        audioState.active || audioState.peerActive || peerIsLive -> CyanPulse
                                        state.isPeerOnline -> EmeraldOnline
                                        else -> TextMuted
                                    },
                                    isPulsing = audioState.active || audioState.peerActive || peerIsLive || state.isPeerOnline,
                                    size = 6.dp
                                )
                            }
                            val statusText = when {
                                audioState.active && audioState.isConnected -> "audio connected"
                                audioState.active -> "connecting audio…"
                                audioState.peerActive -> "audio active"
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

                        // Live Audio toggle
                        IconButton(
                            onClick = {
                                if (audioState.active) {
                                    LiveAudioSession.endCall()
                                } else {
                                    startLiveAudio()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Live Audio",
                                tint = if (audioState.active || audioState.peerActive) CyanPulse else TextSecondary
                            )
                        }

                        // LIVE Keystroke Streaming Toggle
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
                        onEnd = { LiveAudioSession.endCall() }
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
                    if (state.isUploadingMedia) {
                        LinearProgressIndicator(
                            color = CyanPulse,
                            trackColor = SurfaceGraphite,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }

                    state.mediaError?.let { errorMsg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceCarbon)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMsg,
                                style = KalyxMono.Timestamp.copy(color = ErrorRose),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = vm::clearMediaError,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Live Signal Horizon — real-time keystrokes pinned right above the composer
                    AnimatedVisibility(
                        visible = peerIsLive && !state.isSearchOpen,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CyanPulseMuted.copy(alpha = 0.55f))
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LivePulseIndicator(
                                color = CyanPulse,
                                isPulsing = true,
                                size = 7.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${peerName.uppercase()} · LIVE SIGNAL",
                                    style = KalyxMono.LiveBadge.copy(color = CyanPulse)
                                )
                                Text(
                                    text = state.peerLiveDraft.draft,
                                    style = KalyxTypography.bodyMedium.copy(color = TextPrimary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Expandable Quick Action Tray (Photo, Poll/Checklist, Timer)
                    AnimatedVisibility(
                        visible = showQuickTray && !isRecording,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceCarbon)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QuickTrayChip(
                                icon = Icons.Rounded.Image,
                                label = "Photo",
                                tint = CyanPulse,
                                modifier = Modifier.weight(1f)
                            ) {
                                showQuickTray = false
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            QuickTrayChip(
                                icon = Icons.Rounded.DashboardCustomize,
                                label = "Poll / List",
                                tint = ElectricIndigo,
                                modifier = Modifier.weight(1f)
                            ) {
                                showQuickTray = false
                                vm.openUtilitySheet()
                            }
                            QuickTrayChip(
                                icon = Icons.Rounded.Timer,
                                label = if (state.disappearDurationMs != null) "Timer On" else "Timer",
                                tint = if (state.disappearDurationMs != null) CyanPulse else TextSecondary,
                                modifier = Modifier.weight(1f)
                            ) {
                                showQuickTray = false
                                vm.openTimerSheet()
                            }
                        }
                    }

                    HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)

                    // Inline Reply / Thread / Edit context bar
                    val ctxMsg = state.editingMessage ?: state.threadParent ?: state.replyingTo
                    if (ctxMsg != null && !isRecording) {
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

                    if (isRecording) {
                        // Active Voice Note Recording Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = { voiceRecorder.cancel() },
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(SurfaceGraphite, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel recording",
                                    tint = ErrorRose,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Surface(
                                color = SurfaceCarbon,
                                shape = InputBarShape,
                                border = BorderStroke(HairlineStrokeWidth, CyanPulse.copy(alpha = 0.6f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LivePulseIndicator(
                                        color = ErrorRose,
                                        isPulsing = true,
                                        size = 7.dp
                                    )
                                    Text(
                                        text = formatElapsed(recordElapsedMs),
                                        style = KalyxMono.Timestamp.copy(color = TextPrimary)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(22.dp)
                                    ) {
                                        val bars = liveWaveform.ifEmpty { List(16) { 0.16f } }
                                        bars.forEach { amp ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(amp.coerceIn(0.16f, 1f))
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(CyanPulse)
                                            )
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    val result = voiceRecorder.stop()
                                    if (result != null) {
                                        vm.sendVoiceNote(
                                            file = result.file,
                                            durationMs = result.durationMs,
                                            waveform = result.waveform
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(ElectricIndigo, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send voice note",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        // Unified Minimal Composer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = { showQuickTray = !showQuickTray },
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        color = if (showQuickTray) CyanPulseMuted else SurfaceGraphite,
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = if (showQuickTray) Icons.Rounded.Close else Icons.Rounded.Add,
                                    contentDescription = "More actions",
                                    tint = if (showQuickTray) CyanPulse else TextPrimary,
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
                                            else -> "Write a signal..."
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

                            if (state.inputText.isNotBlank()) {
                                IconButton(
                                    onClick = vm::sendMessage,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .background(color = ElectricIndigo, shape = CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = if (state.editingMessage != null) "Save edit" else "Send",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = startVoiceRecording,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .background(color = SurfaceGraphite, shape = CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Record voice note",
                                        tint = CyanPulse,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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

                when {
                    !msg.deleted && (msg.type == "POLL" || msg.type == "CHECKLIST") -> {
                        EditorialUtilityCard(
                            message = msg,
                            currentUid = vm.currentUid,
                            isSelf = msg.senderId == vm.currentUid,
                            onVotePoll = { idx -> vm.votePoll(msg, idx) },
                            onToggleChecklist = { idx, done -> vm.toggleChecklistItem(msg, idx, done) },
                            onLongPress = { vm.selectMessage(msg) }
                        )
                    }
                    !msg.deleted && msg.type == "VOICE" && !msg.audioUrl.isNullOrBlank() -> {
                        VoiceNoteCard(
                            message = msg,
                            isSelf = msg.senderId == vm.currentUid,
                            onLongPress = { vm.selectMessage(msg) }
                        )
                    }
                    !msg.deleted && msg.type == "IMAGE" && !msg.imageUrl.isNullOrBlank() -> {
                        ImageMessageCard(
                            message = msg,
                            isSelf = msg.senderId == vm.currentUid,
                            onLongPress = { vm.selectMessage(msg) }
                        )
                    }
                    else -> {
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

                        val firstUrl = remember(msg.id, msg.text, msg.deleted) {
                            if (msg.deleted) null else LinkPreviewFetcher.extractFirstUrl(msg.text)
                        }
                        if (firstUrl != null) {
                            LinkPreviewCard(
                                url = firstUrl,
                                isSelf = msg.senderId == vm.currentUid
                            )
                        }
                    }
                }

                ThreadBranchSection(
                    replies = replies,
                    isExpanded = state.expandedThreadIds.contains(msg.id),
                    currentUid = vm.currentUid,
                    bookmarkedIds = state.bookmarkedIds,
                    onToggleExpand = { vm.toggleThreadExpanded(msg.id) },
                    onReplyInThread = { vm.startThreadReply(msg) },
                    onLongPressReply = { reply -> vm.selectMessage(reply) },
                    onReactionTap = { reply, emoji -> vm.toggleReaction(reply, emoji) },
                    isParentSelf = msg.senderId == vm.currentUid
                )
            }
        }
    }

    // Channel Deck Sheet (opened by tapping the peer name)
    if (showChannelDeck) {
        ModalBottomSheet(
            onDismissRequest = { showChannelDeck = false },
            containerColor = SurfaceCarbon,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = peerName,
                    style = KalyxTypography.titleMedium
                )
                Text(
                    text = "@$peerUsername",
                    style = KalyxMono.Handle.copy(color = TextMuted)
                )

                HorizontalDivider(color = HairlineBorder, thickness = HairlineStrokeWidth)

                ChannelDeckRow(
                    icon = Icons.Rounded.Search,
                    title = "Search messages",
                    subtitle = "Filter this channel locally"
                ) {
                    showChannelDeck = false
                    if (!state.isSearchOpen) vm.toggleSearch()
                }

                ChannelDeckRow(
                    icon = Icons.Rounded.Timer,
                    title = "Disappearing messages",
                    subtitle = if (state.disappearDurationMs != null) "Active timer" else "Off"
                ) {
                    showChannelDeck = false
                    vm.openTimerSheet()
                }

                ChannelDeckRow(
                    icon = Icons.Rounded.PushPin,
                    title = "Pinned messages",
                    subtitle = if (pinnedMessages.isEmpty()) "None pinned" else "${pinnedMessages.size} pinned"
                ) {
                    showChannelDeck = false
                    latestPinned?.let { pinned ->
                        val targetRootId = pinned.parentThreadId ?: pinned.id
                        val targetIndex = allRootMessages.indexOfFirst { it.id == targetRootId }
                        if (targetIndex >= 0) {
                            coroutineScope.launch {
                                listState.animateScrollToItem(targetIndex)
                            }
                        }
                    }
                }

                ChannelDeckRow(
                    icon = Icons.Rounded.VerifiedUser,
                    title = "Encryption",
                    subtitle = when {
                        safetyNumber.isBlank() -> "Waiting for peer key…"
                        isPeerVerified -> "Verified · End-to-end encrypted"
                        else -> "Tap to verify safety number"
                    }
                ) {
                    showChannelDeck = false
                    if (safetyNumber.isNotBlank()) showSafetySheet = true
                }
            }
        }
    }

    // Photo preview & optional caption dialog
    pendingImageUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImageUri = null },
            containerColor = SurfaceCarbon,
            shape = BentoTileShape,
            title = {
                Text("Send Photo", style = KalyxTypography.titleMedium)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    OutlinedTextField(
                        value = pendingImageCaption,
                        onValueChange = { pendingImageCaption = it },
                        placeholder = {
                            Text(
                                "Add a caption (optional)",
                                style = KalyxTypography.bodyMedium.copy(color = TextMuted)
                            )
                        },
                        singleLine = true,
                        shape = InputBarShape,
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
                    onClick = {
                        val selectedUri = uri
                        val caption = pendingImageCaption
                        pendingImageUri = null
                        pendingImageCaption = ""
                        coroutineScope.launch {
                            val file = MediaHelper.compressUriToJpeg(context, selectedUri)
                            if (file != null) {
                                vm.sendImage(file, caption)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo),
                    shape = InputBarShape
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImageUri = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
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

    // Phase 5 — Step 1: Safety Number Verification Sheet
    if (showSafetySheet && safetyNumber.isNotBlank()) {
        SafetyNumberSheet(
            peerName = peerName,
            safetyNumber = safetyNumber,
            isVerified = isPeerVerified,
            onToggleVerified = { verified ->
                KalyxE2EE.setPeerVerified(context, peerUid, safetyNumber, verified)
                isPeerVerified = verified
            },
            onDismiss = { showSafetySheet = false }
        )
    }
}

@Composable
private fun QuickTrayChip(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceGraphite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = KalyxMono.Timestamp.copy(color = TextPrimary)
            )
        }
    }
}

@Composable
private fun ChannelDeckRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceGraphite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = CyanPulse,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = KalyxTypography.bodyLarge.copy(color = TextPrimary)
                )
                Text(
                    text = subtitle,
                    style = KalyxMono.Timestamp.copy(color = TextMuted)
                )
            }
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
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
