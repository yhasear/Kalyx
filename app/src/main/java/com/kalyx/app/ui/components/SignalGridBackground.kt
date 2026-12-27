package com.kalyx.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kalyx.app.ui.theme.GridBackground
import com.kalyx.app.ui.theme.GridLineColor

@Composable
fun SignalGridBackground(
    modifier: Modifier = Modifier,
    gridSpacing: Dp = 44.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GridBackground)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = gridSpacing.toPx()
            val strokeWidth = 1.dp.toPx()

            var x = step
            while (x < size.width) {
                drawLine(
                    color = GridLineColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = strokeWidth
                )
                x += step
            }

            var y = step
            while (y < size.height) {
                drawLine(
                    color = GridLineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = strokeWidth
                )
                y += step
            }
        }
        content()
    }
}
