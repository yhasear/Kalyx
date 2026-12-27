package com.kalyx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kalyx.app.ui.theme.*

@Composable
fun KalyxAvatar(
    displayName: String,
    avatarUrl: String,
    size: Dp = 44.dp,
    borderColor: Color = HairlineBorder,
    modifier: Modifier = Modifier
) {
    val initial = displayName.trim().firstOrNull()?.uppercase() ?: "K"

    Surface(
        shape = CircleShape,
        color = SurfaceGraphite,
        border = BorderStroke(HairlineStrokeWidth, borderColor),
        modifier = modifier.size(size)
    ) {
        if (avatarUrl.isNotBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceGraphite)
            ) {
                Text(
                    text = initial,
                    style = KalyxTypography.titleMedium.copy(
                        color = CyanPulse,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}
