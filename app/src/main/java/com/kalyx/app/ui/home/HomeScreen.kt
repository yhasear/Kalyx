package com.kalyx.app.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.kalyx.app.MainActivity
import com.kalyx.app.data.local.MediaHelper
import com.kalyx.app.data.local.PrivacyPrefs
import com.kalyx.app.data.repository.ChatRepository
import com.kalyx.app.data.repository.CloudinaryUploader
import com.kalyx.app.data.repository.StoryRepository
import com.kalyx.app.ui.components.ActiveCallReturnBar
import com.kalyx.app.ui.components.ActivityKind
import com.kalyx.app.ui.components.ActivityNotification
import com.kalyx.app.ui.components.BentoLiveAudioPill
import com.kalyx.app.ui.components.BentoTile
import com.kalyx.app.ui.components.KalyxAvatar
import com.kalyx.app.ui.components.KalyxEmptyState
import com.kalyx.app.ui.components.NotificationFeedSheet
import com.kalyx.app.ui.components.OfflineBanner
import com.kalyx.app.ui.components.PrivacySettingsSheet
import com.kalyx.app.ui.components.StoriesBar
import com.kalyx.app.ui.components.StoryAuthorGroup
import com.kalyx.app.ui.components.StoryViewerDialog
import com.kalyx.app.ui.components.rememberIsOnline
import com.kalyx.app.ui.theme.*
import kotlinx.coroutines.launch

private enum class HomeTab(val label: String, val icon: ImageVector) {
    CHATS("Chats", Icons.Rounded.ChatBubbleOutline),
    SPACES("Spaces", Icons.Rounded.GraphicEq),
    GROUPS("Groups", Icons.Rounded.Groups),
    PROFILE("Profile", Icons.Rounded.PersonOutline)
}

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
    val scope = rememberCoroutineScope()
    val uploader = remember { CloudinaryUploader() }
    val chatRepo = remember { ChatRepository() }
    val storyRepo = remember { StoryRepository() }
    val activeStories by storyRepo.observeActiveStories().collectAsState(initial = emptyList())
    val isOnline by rememberIsOnline()

    var currentTab by remember { mutableStateOf(HomeTab.CHATS) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var blockScreenshots by remember { mutableStateOf(privacyPrefs.blockScreenshots) }
    var appLockEnabled by remember { mutableStateOf(privacyPrefs.appLockEnabled) }
    var hasPrimaryPin by remember { mutableStateOf(privacyPrefs.hasPrimaryPin) }
    var hasDecoyPin by remember { mutableStateOf(privacyPrefs.hasDecoyPin) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var isUploadingStory by remember { mutableStateOf(false) }
    var activeStoryGroup by remember { mutableStateOf<StoryAuthorGroup?>(null) }
    var localAvatarUrl by remember(state.currentUser?.avatarUrl) {
        mutableStateOf(state.currentUser?.avatarUrl.orEmpty())
    }

    val currentUid = state.currentUser?.uid.orEmpty()
    val directItems = remember(state.items) { state.items.filter { !it.conversation.isGroup } }
    val groupItems = remember(state.items) { state.items.filter { it.conversation.isGroup } }

    val notifications = remember(state.items, activeStories, currentUid) {
        val unreadAlerts = state.items
            .filter { it.unreadCount > 0L }
            .map { item ->
                val isGroup = item.conversation.isGroup
                val title = if (isGroup) item.conversation.groupName.ifBlank { "Group" } else item.peerName
                val subtitle = if (isGroup) {
                    "${item.conversation.participants.size} members · ${item.conversation.lastMessage}"
                } else {
                    item.conversation.lastMessage
                }
                ActivityNotification(
                    id = "msg_${item.conversation.id}",
                    kind = if (isGroup) ActivityKind.GROUP_MESSAGE else ActivityKind.DIRECT_MESSAGE,
                    title = title,
                    subtitle = subtitle,
                    timestamp = item.conversation.updatedAt,
                    badgeCount = item.unreadCount,
                    onClick = {
                        showNotificationsSheet = false
                        onOpenChat(
                            item.conversation.id,
                            item.peerUid,
                            title,
                            if (isGroup) "${item.conversation.participants.size} members" else item.peerUsername
                        )
                    }
                )
            }

        val storyViewAlerts = activeStories
            .filter { it.authorUid == currentUid && it.viewers.size > 1 }
            .map { story ->
                val count = (story.viewers.size - 1).coerceAtLeast(0)
                ActivityNotification(
                    id = "story_${story.id}",
                    kind = ActivityKind.STORY_VIEW,
                    title = "Story views",
                    subtitle = "$count ${if (count == 1) "person viewed" else "people viewed"} your story",
                    timestamp = story.createdAt,
                    onClick = {
                        showNotificationsSheet = false
                        activeStoryGroup = StoryAuthorGroup(
                            authorUid = currentUid,
                            authorName = state.currentUser?.displayName.orEmpty().ifBlank { "You" },
                            authorUsername = state.currentUser?.username.orEmpty(),
                            authorAvatarUrl = localAvatarUrl,
                            stories = activeStories.filter { it.authorUid == currentUid }.sortedBy { it.createdAt },
                            hasUnseen = false
                        )
                    }
                )
            }

        (unreadAlerts + storyViewAlerts).sortedByDescending { it.timestamp }
    }
    val hasUnreadActivity = notifications.any { it.badgeCount > 0L }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && currentUid.isNotBlank()) {
            scope.launch {
                isUploadingAvatar = true
                val file = MediaHelper.compressUriToJpeg(context, uri, maxDimension = 512, quality = 85)
                if (file != null) {
                    try {
                        uploader.uploadFile(
                            file = file,
                            resourceType = "image",
                            mimeType = "image/jpeg"
                        ).onSuccess { url ->
                            localAvatarUrl = url
                            FirebaseFirestore.getInstance()
                                .collection("users")
                                .document(currentUid)
                                .update("avatarUrl", url)
                        }
                    } finally {
                        file.delete()
                    }
                }
                isUploadingAvatar = false
            }
        }
    }

    val storyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val user = state.currentUser
        if (uri != null && user != null) {
            scope.launch {
                isUploadingStory = true
                val file = MediaHelper.compressUriToJpeg(context, uri, maxDimension = 1080, quality = 85)
                if (file != null) {
                    try {
                        uploader.uploadFile(
                            file = file,
                            resourceType = "image",
                            mimeType = "image/jpeg"
                        ).onSuccess { url ->
                            storyRepo.postStory(author = user, mediaUrl = url)
                        }
                    } finally {
                        file.delete()
                    }
                }
                isUploadingStory = false
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBackground,
        floatingActionButton = {
            if (currentTab == HomeTab.CHATS || currentTab == HomeTab.GROUPS) {
                FloatingActionButton(
                    onClick = {
                        if (currentTab == HomeTab.GROUPS) {
                            vm.openNewGroupDialog()
                        } else {
                            vm.openNewChatDialog()
                        }
                    },
                    containerColor = CyanPulse,
                    contentColor = ObsidianBackground,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (currentTab == HomeTab.GROUPS) "New Group" else "New Channel"
                    )
                }
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                NavigationBar(
                    containerColor = SurfaceCarbon,
                    tonalElevation = 0.dp
                ) {
                    HomeTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) CyanPulse else TextSecondary
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = KalyxTypography.labelSmall.copy(
                                        color = if (selected) CyanPulse else TextSecondary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = CyanPulse.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.clickable(enabled = !isUploadingAvatar && currentUid.isNotBlank()) {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        KalyxAvatar(
                            displayName = state.currentUser?.displayName.orEmpty().ifBlank { "Kalyx" },
                            avatarUrl = localAvatarUrl,
                            size = 42.dp,
                            borderColor = if (isUploadingAvatar) CyanPulse else HairlineBorder
                        )
                        if (isUploadingAvatar) {
                            CircularProgressIndicator(
                                color = CyanPulse,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = when (currentTab) {
                                HomeTab.CHATS -> "KALYX"
                                HomeTab.SPACES -> "SPACES"
                                HomeTab.GROUPS -> "GROUPS"
                                HomeTab.PROFILE -> "PROFILE"
                            },
                            style = KalyxTypography.headlineSmall.copy(letterSpacing = 2.sp)
                        )
                        Text(
                            text = state.currentUser?.let { "@${it.username}" } ?: "connecting...",
                            style = KalyxMono.Handle.copy(color = CyanPulse)
                        )
                    }
                }

                if (currentTab != HomeTab.PROFILE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showNotificationsSheet = true }) {
                            Box {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = "Activity",
                                    tint = if (hasUnreadActivity) CyanPulse else TextSecondary
                                )
                                if (hasUnreadActivity) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(CyanPulse)
                                    )
                                }
                            }
                        }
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
                                tint = if (blockScreenshots || appLockEnabled || hasPrimaryPin || hasDecoyPin) CyanPulse else TextSecondary
                            )
                        }
                    }
                }
            }

            OfflineBanner(visible = !isOnline)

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
                when (currentTab) {
                    HomeTab.CHATS -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StoriesBar(
                                currentUid = currentUid,
                                currentDisplayName = state.currentUser?.displayName.orEmpty(),
                                currentAvatarUrl = localAvatarUrl,
                                stories = activeStories,
                                isUploading = isUploadingStory,
                                onAddStoryClick = {
                                    storyPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onOpenGroup = { group -> activeStoryGroup = group }
                            )

                            if (directItems.isEmpty()) {
                                KalyxEmptyState(
                                    icon = Icons.Rounded.ChatBubbleOutline,
                                    title = "Quiet here.",
                                    subtitle = "Tap + to open a private channel by @username.",
                                    actionLabel = "New Channel",
                                    onAction = vm::openNewChatDialog,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 80.dp)
                                )
                            } else {
                                BentoConversationGrid(
                                    items = directItems,
                                    onOpenChat = onOpenChat
                                )
                            }
                        }
                    }

                    HomeTab.SPACES -> {
                        KalyxEmptyState(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Spaces coming soon.",
                            subtitle = "Live audio rooms and quiet drop-in sessions are next on the roadmap.",
                            actionLabel = "Back to Chats",
                            onAction = { currentTab = HomeTab.CHATS },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 80.dp)
                        )
                    }

                    HomeTab.GROUPS -> {
                        if (groupItems.isEmpty()) {
                            KalyxEmptyState(
                                icon = Icons.Rounded.Groups,
                                title = "No groups yet.",
                                subtitle = "Create a private group for shared threads, polls, and checklists.",
                                actionLabel = "New Group",
                                onAction = vm::openNewGroupDialog,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 80.dp)
                            )
                        } else {
                            BentoConversationGrid(
                                items = groupItems,
                                onOpenChat = onOpenChat
                            )
                        }
                    }

                    HomeTab.PROFILE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Profile Card
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(BentoTileShape)
                                    .background(SurfaceCarbon)
                                    .border(1.dp, HairlineBorder, BentoTileShape)
                                    .clickable(enabled = !isUploadingAvatar && currentUid.isNotBlank()) {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                KalyxAvatar(
                                    displayName = state.currentUser?.displayName.orEmpty().ifBlank { "Kalyx" },
                                    avatarUrl = localAvatarUrl,
                                    size = 56.dp,
                                    borderColor = CyanPulse
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = state.currentUser?.displayName.orEmpty().ifBlank { "Kalyx User" },
                                        style = KalyxTypography.titleMedium.copy(color = TextPrimary)
                                    )
                                    Text(
                                        text = state.currentUser?.let { "@${it.username}" } ?: "",
                                        style = KalyxMono.Handle.copy(color = CyanPulse)
                                    )
                                    Text(
                                        text = if (isUploadingAvatar) "Uploading photo..." else "Tap to change avatar",
                                        style = KalyxTypography.bodySmall.copy(color = TextSecondary)
                                    )
                                }
                            }

                            ProfileActionRow(
                                icon = Icons.Rounded.Bookmarks,
                                title = "Saved Vault",
                                subtitle = "Bookmarked messages & media",
                                accent = CyanPulse,
                                onClick = onOpenVault
                            )
                            ProfileActionRow(
                                icon = Icons.Rounded.Shield,
                                title = "Privacy & Security",
                                subtitle = if (appLockEnabled || hasPrimaryPin || hasDecoyPin || blockScreenshots) {
                                    "Protection active"
                                } else {
                                    "Configure PIN, decoy & screenshot lock"
                                },
                                accent = if (blockScreenshots || appLockEnabled || hasPrimaryPin || hasDecoyPin) CyanPulse else TextSecondary,
                                onClick = { showPrivacySheet = true }
                            )
                            ProfileActionRow(
                                icon = Icons.Rounded.Logout,
                                title = "Sign Out",
                                subtitle = "Disconnect this device",
                                accent = ErrorRose,
                                onClick = { vm.signOut(onSignedOut) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationFeedSheet(
            items = notifications,
            onMarkAllRead = {
                scope.launch {
                    state.items
                        .filter { it.unreadCount > 0L }
                        .forEach { chatRepo.clearUnread(it.conversation.id, currentUid) }
                }
            },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    activeStoryGroup?.let { group ->
        StoryViewerDialog(
            group = group,
            currentUid = currentUid,
            onMarkViewed = { storyId ->
                scope.launch { storyRepo.markViewed(storyId, currentUid) }
            },
            onDeleteStory = { storyId ->
                scope.launch { storyRepo.deleteStory(storyId) }
            },
            onDismiss = { activeStoryGroup = null }
        )
    }

    if (showPrivacySheet) {
        PrivacySettingsSheet(
            blockScreenshots = blockScreenshots,
            appLockEnabled = appLockEnabled,
            hasPrimaryPin = hasPrimaryPin,
            hasDecoyPin = hasDecoyPin,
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
            onSetPrimaryPin = { pin ->
                if (activity != null) {
                    activity.setPrimaryPin(pin)
                } else {
                    privacyPrefs.setPrimaryPin(pin)
                }
                hasPrimaryPin = pin.isNotBlank()
            },
            onSetDecoyPin = { pin ->
                if (activity != null) {
                    activity.setDecoyPin(pin)
                } else {
                    privacyPrefs.setDecoyPin(pin)
                }
                hasDecoyPin = pin.isNotBlank()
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
                            focusedBorderColor = CyanPulse,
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPulse,
                        contentColor = ObsidianBackground
                    ),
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

    if (state.isNewGroupDialogOpen) {
        AlertDialog(
            onDismissRequest = vm::dismissNewGroupDialog,
            containerColor = SurfaceCarbon,
            titleContentColor = TextPrimary,
            shape = BentoTileShape,
            title = {
                Text("New Group", style = KalyxTypography.headlineSmall)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.newGroupName,
                        onValueChange = vm::onNewGroupNameChange,
                        singleLine = true,
                        placeholder = { Text("Group name", color = TextMuted) },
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
                    OutlinedTextField(
                        value = state.newGroupHandles,
                        onValueChange = vm::onNewGroupHandlesChange,
                        singleLine = false,
                        maxLines = 3,
                        placeholder = {
                            Text(
                                "@alice, @bob, @charlie",
                                style = KalyxMono.Handle.copy(color = TextMuted)
                            )
                        },
                        textStyle = KalyxMono.Handle.copy(color = TextPrimary, fontSize = 13.sp),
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
                    if (state.newGroupError != null) {
                        Text(
                            text = state.newGroupError!!,
                            style = KalyxTypography.bodyMedium.copy(color = ErrorRose, fontSize = 12.sp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.startNewGroup(onOpenChat) },
                    enabled = !state.isCreatingGroup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPulse,
                        contentColor = ObsidianBackground
                    ),
                    shape = InputBarShape
                ) {
                    Text(if (state.isCreatingGroup) "Creating..." else "Create")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissNewGroupDialog) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun BentoConversationGrid(
    items: List<BentoConversationItem>,
    onOpenChat: (chatId: String, peerUid: String, peerName: String, peerUsername: String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> item.conversation.id },
            span = { index, _ ->
                GridItemSpan(if (index == 0) 2 else 1)
            }
        ) { index, item ->
            val chatId = item.conversation.id
            val isGroup = item.conversation.isGroup
            val title = if (isGroup) item.conversation.groupName.ifBlank { "Group" } else item.peerName
            val subtitle = if (isGroup) "${item.conversation.participants.size} members" else item.peerUsername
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
                    displayName = title,
                    username = subtitle,
                    preview = if (isLiveAudioActive) {
                        "Live Audio active"
                    } else if (isLive) {
                        item.liveDraft.draft
                    } else {
                        item.conversation.lastMessage
                    },
                    timestamp = item.conversation.updatedAt,
                    unreadCount = item.unreadCount,
                    isOnline = if (isGroup) false else item.isOnline,
                    isLiveDraft = isLive || isLiveAudioActive,
                    isFeatured = index == 0,
                    onClick = {
                        onOpenChat(
                            chatId,
                            item.peerUid,
                            title,
                            subtitle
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

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BentoTileShape)
            .background(SurfaceCarbon)
            .border(1.dp, HairlineBorder, BentoTileShape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = title, tint = accent)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = KalyxTypography.titleSmall.copy(color = TextPrimary))
            Text(text = subtitle, style = KalyxTypography.bodySmall.copy(color = TextSecondary))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextMuted
        )
    }
}
