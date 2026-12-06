package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors

val LocalBottomChrome = compositionLocalOf { 0.dp }

@Composable
fun Modifier.memaoGlass(shape: Shape, content: Boolean = false): Modifier {
    val colors = LocalMemaoColors.current
    return this
        .shadow(10.dp, shape, clip = false, ambientColor = colors.ink.copy(alpha = 0.08f), spotColor = colors.ink.copy(alpha = 0.10f))
        .clip(shape)
        .background(if (content) colors.glassContent else colors.glass)
        .border(1.dp, colors.glassBorder, shape)
}

@Composable
fun Atmosphere(modifier: Modifier = Modifier) {
    val colors = LocalMemaoColors.current
    Box(modifier.fillMaxSize().background(colors.field)) {
        Orb(240.dp, 72.dp, (-40).dp, colors.orbCool, Alignment.TopEnd)
        Orb(280.dp, (-70).dp, 80.dp, colors.orbWarm, Alignment.BottomStart)
        Orb(180.dp, 24.dp, 0.dp, colors.orbMist, Alignment.CenterStart)
    }
}

@Composable
private fun BoxScope.Orb(size: Dp, x: Dp, y: Dp, color: Color, alignment: Alignment) {
    Box(Modifier.align(alignment).offset(x, y).size(size).blur(36.dp).background(color, CircleShape))
}
