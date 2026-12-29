package com.kalyx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kalyx.app.data.model.Story
import com.kalyx.app.ui.theme.*
import kotlinx.coroutines.delay

data class StoryAuthorGroup(
    val authorUid: String,
    val authorName: String,
    val authorUsername: String,
    val authorAvatarUrl: String,
    val stories: List<Story>,
    val hasUnseen: Boolean
)

@Composable
fun StoriesBar(
    currentUid: String,
    currentDisplayName: String,
    currentAvatarUrl: String,
    stories: List<Story>,
    isUploading: Boolean,
    onAddStoryClick: () -> Unit,
    onOpenGroup: (StoryAuthorGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val myStories = remember(stories, currentUid) {
        stories.filter { it.authorUid == currentUid }.sortedBy { it.createdAt }
    }
    val otherGroups = remember(stories, currentUid) {
        stories
            .filter { it.authorUid != currentUid }
            .groupBy { it.authorUid }
            .map { (uid, list) ->
                val latest = list.maxByOrNull { it.createdAt } ?: list.first()
                StoryAuthorGroup(
                    authorUid = uid,
                    authorName = latest.authorName,
                    authorUsername = latest.authorUsername,
                    authorAvatarUrl = latest.authorAvatarUrl,
                    stories = list.sortedBy { it.createdAt },
                    hasUnseen = list.any { currentUid !in it.viewers }
                )
            }
            .sortedByDescending { it.hasUnseen }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "STORIES",
            style = KalyxMono.Handle.copy(
                color = TextSecondary,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp
            )
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            // My Story slot
            item(key = "my_story") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(62.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(58.dp)
                            .clickable(enabled = !isUploading) {
                                if (myStories.isNotEmpty()) {
                                    onOpenGroup(
                                        StoryAuthorGroup(
                                            authorUid = currentUid,
                                            authorName = currentDisplayName.ifBlank { "You" },
                                            authorUsername = "you",
                                            authorAvatarUrl = currentAvatarUrl,
                                            stories = myStories,
                                            hasUnseen = false
                                        )
                                    )
                                } else {
                                    onAddStoryClick()
                                }
                            }
                    ) {
                        KalyxAvatar(
                            displayName = currentDisplayName.ifBlank { "K" },
                            avatarUrl = currentAvatarUrl,
                            size = 54.dp,
                            borderColor = if (myStories.isNotEmpty()) CyanPulse else HairlineBorder
                        )
                        if (isUploading) {
                            CircularProgressIndicator(
                                color = CyanPulse,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(58.dp)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(CyanPulse)
                                    .border(2.dp, ObsidianBackground, CircleShape)
                                    .clickable { onAddStoryClick() }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add story",
                                    tint = ObsidianBackground,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "My Story",
                        style = KalyxTypography.labelSmall.copy(color = TextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Other users' active stories
            items(items = otherGroups, key = { it.authorUid }) { group ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(62.dp)
                        .clickable { onOpenGroup(group) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (group.hasUnseen) 2.dp else 1.dp,
                                color = if (group.hasUnseen) CyanPulse else HairlineBorder,
                                shape = CircleShape
                            )
                            .padding(3.dp)
                    ) {
                        KalyxAvatar(
                            displayName = group.authorName.ifBlank { "?" },
                            avatarUrl = group.authorAvatarUrl,
                            size = 50.dp,
                            borderColor = Color.Transparent
                        )
                    }
                    Text(
                        text = group.authorName.substringBefore(" "),
                        style = KalyxTypography.labelSmall.copy(
                            color = if (group.hasUnseen) TextPrimary else TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun StoryViewerDialog(
    group: StoryAuthorGroup,
    currentUid: String,
    onMarkViewed: (String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var index by remember(group.authorUid) { mutableIntStateOf(0) }
    val story = group.stories.getOrNull(index) ?: run {
        onDismiss()
        return
    }
    val isMine = story.authorUid == currentUid

    LaunchedEffect(story.id) {
        if (!isMine && currentUid !in story.viewers) {
            onMarkViewed(story.id)
        }
        delay(5000L)
        if (index < group.stories.lastIndex) {
            index += 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable {
                    if (index < group.stories.lastIndex) index += 1 else onDismiss()
                }
        ) {
            AsyncImage(
                model = story.mediaUrl,
                contentDescription = story.caption.ifBlank { "Story" },
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // Top progress bars + header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    group.stories.forEachIndexed { i, _ ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(if (i <= index) CyanPulse else Color.White.copy(alpha = 0.3f))
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KalyxAvatar(
                            displayName = story.authorName.ifBlank { "?" },
                            avatarUrl = story.authorAvatarUrl,
                            size = 34.dp,
                            borderColor = CyanPulse
                        )
                        Column {
                            Text(
                                text = if (isMine) "Your Story" else story.authorName,
                                style = KalyxTypography.titleSmall.copy(color = Color.White)
                            )
                            Text(
                                text = "@${story.authorUsername}",
                                style = KalyxMono.Handle.copy(color = CyanPulse, fontSize = 11.sp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isMine) {
                            IconButton(
                                onClick = {
                                    onDeleteStory(story.id)
                                    if (group.stories.size <= 1) onDismiss()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete story",
                                    tint = ErrorRose
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom caption / viewer count
            if (story.caption.isNotBlank() || isMine) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = story.caption,
                        style = KalyxTypography.bodyMedium.copy(color = Color.White),
                        modifier = Modifier.weight(1f)
                    )
                    if (isMine) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = CyanPulse,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${(story.viewers.size - 1).coerceAtLeast(0)}",
                                style = KalyxMono.Handle.copy(color = Color.White, fontSize = 12.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}
