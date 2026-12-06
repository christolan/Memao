package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors

val LocalBottomChrome = compositionLocalOf { 0.dp }

internal val BottomChromeClearance = 120.dp

@Composable
fun Modifier.memaoGlass(shape: Shape, content: Boolean = false): Modifier {
    val colors = LocalMemaoColors.current
    return this
        .shadow(10.dp, shape, clip = false, ambientColor = colors.ink.copy(alpha = 0.08f), spotColor = colors.ink.copy(alpha = 0.10f))
        .background(if (content) colors.glassContent else colors.glass, shape)
        .border(1.dp, colors.glassBorder, shape)
}

@Composable
fun Atmosphere(modifier: Modifier = Modifier) {
    val colors = LocalMemaoColors.current
    Box(
        modifier.fillMaxSize().drawBehind {
            drawRect(colors.field)
            fun glow(center: Offset, radius: Float, color: Color) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color, color.copy(alpha = 0f)),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            glow(Offset(size.width + 48.dp.toPx(), 72.dp.toPx()), 190.dp.toPx(), colors.orbCool)
            glow(Offset((-80).dp.toPx(), size.height - 90.dp.toPx()), 210.dp.toPx(), colors.orbWarm)
            glow(Offset(size.width * 0.2f, size.height * 0.46f), 140.dp.toPx(), colors.orbMist.copy(alpha = 0.9f))
        },
    )
}
