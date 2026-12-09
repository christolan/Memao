package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntSize
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MemaoColors

@Composable
fun Modifier.memaoGlass(shape: Shape, content: Boolean = false): Modifier {
    val colors = LocalMemaoColors.current
    val top = if (content) colors.glassContent else colors.glass
    val bottom = top.copy(alpha = top.alpha * if (content) .70f else .54f)
    return glassSurface(shape, top, bottom)
}

@Composable
internal fun Modifier.memaoFloatingGlass(shape: Shape): Modifier {
    val colors = LocalMemaoColors.current
    val tint = colors.glass.compositeOver(colors.field)
    return glassSurface(shape, tint.copy(alpha = .995f), tint.copy(alpha = .99f))
}

@Composable
internal fun Modifier.memaoDockGlass(shape: Shape, backdrop: GlassBackdrop, action: Boolean = false): Modifier {
    val colors = LocalMemaoColors.current
    if (action) {
        val tint = colors.action
        val border = if (tint.floatingEdge == Color.Transparent) colors.glassBorder else tint.floatingEdge
        return glassSurface(shape, tint.floatingTop.copy(alpha = .78f), tint.floatingBottom.copy(alpha = .66f), border, backdrop)
    }
    return glassSurface(shape, colors.glass, colors.glass.copy(alpha = colors.glass.alpha * .72f), backdrop = backdrop)
}

@Composable
private fun Modifier.glassSurface(
    shape: Shape,
    top: Color,
    bottom: Color,
    border: Color = LocalMemaoColors.current.glassBorder,
    backdrop: GlassBackdrop? = null,
): Modifier {
    val colors = LocalMemaoColors.current
    val edge = colors.ink.copy(alpha = 0.10f)
    return shadow(10.dp, shape, clip = false, ambientColor = edge, spotColor = edge)
        .clip(shape)
        .then(if (backdrop == null) Modifier else backdrop.surface())
        .background(Brush.verticalGradient(listOf(top, bottom)))
        .border(1.dp, border, shape)
}

@Composable
internal fun Modifier.memaoFloatingAction(shape: Shape): Modifier {
    val colors = LocalMemaoColors.current
    val action = colors.action
    if (action.floatingEdge != Color.Transparent) {
        return glassSurface(shape, action.floatingTop, action.floatingBottom, action.floatingEdge)
    }
    val shadow = colors.ink.copy(alpha = .25f)
    return shadow(12.dp, shape, clip = false, ambientColor = shadow, spotColor = shadow)
        .clip(shape)
        .background(action.fill)
}

@Composable
internal fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

internal class GlassBackdrop(private val layer: GraphicsLayer) {
    private var origin by mutableStateOf(Offset.Zero)

    fun source(colors: MemaoColors): Modifier = Modifier
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val radius = 18.dp.toPx()
            layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            layer.record(this, layoutDirection, size.roundToIntSize()) { drawAtmosphere(colors) }
            onDrawBehind { drawAtmosphere(colors) }
        }

    @Composable
    fun surface(): Modifier {
        var position by remember { mutableStateOf(Offset.Zero) }
        return Modifier
            .onGloballyPositioned { position = it.positionInRoot() }
            .drawBehind {
                val offset = origin - position
                translate(offset.x, offset.y) { drawLayer(layer) }
            }
    }
}

@Composable
internal fun Atmosphere(backdrop: GlassBackdrop?) {
    val colors = LocalMemaoColors.current
    val background = backdrop?.source(colors) ?: Modifier.drawBehind { drawAtmosphere(colors) }
    Spacer(Modifier.fillMaxSize().then(background))
}

private fun DrawScope.drawAtmosphere(colors: MemaoColors) {
    drawRect(colors.field)
    glow(colors.fieldLight, -.06f, -.08f, 460f, 290f)
    glow(colors.orbCool.copy(alpha = .55f), 1.08f, 0f, 380f, 260f)
    glow(colors.orbWarm.copy(alpha = .36f), .84f, 1.08f, 310f, 230f)
    glow(colors.orbMist.copy(alpha = .34f), 0f, .72f, 240f, 210f)
    glow(colors.orbCool, 1f, .26f, 178f, 178f)
    glow(colors.orbWarm, .12f, .69f, 184f, 150f)
    glow(colors.orbMist.copy(alpha = .9f), .40f, .59f, 134f, 134f)
}

private fun DrawScope.glow(color: Color, x: Float, y: Float, radiusX: Float, radiusY: Float) {
    val center = Offset(size.width * x, size.height * y)
    val radius = radiusX.dp.toPx()
    scale(1f, radiusY / radiusX, pivot = center) {
        drawCircle(
            Brush.radialGradient(
                0f to color, .40f to color, .72f to color.copy(alpha = color.alpha * .42f),
                1f to color.copy(alpha = 0f), center = center, radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}
