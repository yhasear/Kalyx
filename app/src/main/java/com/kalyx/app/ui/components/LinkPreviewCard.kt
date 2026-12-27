package com.kalyx.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kalyx.app.data.local.LinkPreviewData
import com.kalyx.app.data.local.LinkPreviewFetcher
import com.kalyx.app.ui.theme.*

@Composable
fun LinkPreviewCard(
    url: String,
    isSelf: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = if (isSelf) ElectricIndigo else CyanPulse
    var preview by remember(url) { mutableStateOf<LinkPreviewData?>(null) }

    LaunchedEffect(url) {
        preview = LinkPreviewFetcher.fetch(url)
    }

    AnimatedVisibility(
        visible = preview != null,
        enter = fadeIn(KalyxMotion.smoothSpring()) + expandVertically(KalyxMotion.snappySpring())
    ) {
        val data = preview ?: return@AnimatedVisibility

        Box(
            contentAlignment = if (isSelf) Alignment.CenterEnd else Alignment.CenterStart,
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.Top
            ) {
                if (!isSelf) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(accent.copy(alpha = 0.7f))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Surface(
                    color = SurfaceCarbon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(data.url))
                                context.startActivity(intent)
                            }
                        }
                ) {
                    Column {
                        if (!data.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = data.imageUrl,
                                contentDescription = data.title ?: data.domain,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                            )
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = (data.siteName ?: data.domain).uppercase(),
                                    style = KalyxMono.LiveBadge.copy(color = accent),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!data.title.isNullOrBlank()) {
                                Text(
                                    text = data.title,
                                    style = KalyxTypography.bodyMedium.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!data.description.isNullOrBlank()) {
                                Text(
                                    text = data.description,
                                    style = KalyxMono.Timestamp.copy(color = TextSecondary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isSelf) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(accent.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}
