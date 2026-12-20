package com.xiaojiwei.memao.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MemaoColors
import kotlinx.coroutines.flow.filterNotNull

@Composable
fun Modifier.memaoGlass(shape: Shape, content: Boolean = false): Modifier {
    val colors = LocalMemaoColors.current
    val top = if (content) colors.glassContent else colors.glass
    val bottom = if (content) colors.glassContentBottom else colors.glassBottom
    return glassSurface(shape, top, bottom)
}

internal enum class GlassFade { None, Top, Bottom }

@Composable
internal fun Modifier.memaoFloatingGlass(shape: Shape, fade: GlassFade = GlassFade.None): Modifier {
    val colors = LocalMemaoColors.current
    return glassSurface(shape, colors.glassFloating, colors.glassFloating, fade = fade)
}

@Composable
internal fun Modifier.memaoDockGlass(shape: Shape, backdrop: GlassBackdrop, action: Boolean = false): Modifier {
    val colors = LocalMemaoColors.current
    if (action) {
        val tint = colors.action
        val border = if (tint.floatingEdge == Color.Transparent) colors.glassBorder else tint.floatingEdge
        return glassSurface(shape, tint.floatingTop.copy(alpha = .78f), tint.floatingBottom.copy(alpha = .66f), border, backdrop)
    }
    return glassSurface(shape, colors.glassFloating, colors.glassFloating, backdrop = backdrop)
}

@Composable
private fun Modifier.glassSurface(
    shape: Shape,
    top: Color,
    bottom: Color,
    border: Color = LocalMemaoColors.current.glassBorder,
    backdrop: GlassBackdrop? = null,
    fade: GlassFade = GlassFade.None,
): Modifier {
    val colors = LocalMemaoColors.current
    val shadowColor = colors.glassShadow
    val fadeColor = colors.glassFade
    val fill = when (fade) {
        GlassFade.None -> Brush.verticalGradient(listOf(top, bottom))
        GlassFade.Bottom -> Brush.verticalGradient(0f to top, .5f to top, 1f to fadeColor)
        GlassFade.Top -> Brush.verticalGradient(0f to fadeColor, .5f to bottom, 1f to bottom)
    }
    return shadow(8.dp, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .shadow(2.dp, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .clip(shape)
        .then(if (backdrop == null) Modifier else backdrop.surface())
        .background(fill)
        .glassRims(shape, fade, colors.glassRim, border)
}

private fun Modifier.glassRims(shape: Shape, fade: GlassFade, outer: Color, inner: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.dp.toPx()
    drawOutline(shape.createOutline(size, layoutDirection, this), rimBrush(fade, outer), style = Stroke(stroke))
    translate(stroke, stroke) {
        drawOutline(
            shape.createOutline(Size(size.width - stroke * 2, size.height - stroke * 2), layoutDirection, this),
            rimBrush(fade, inner),
            style = Stroke(stroke),
        )
    }
}

private fun rimBrush(fade: GlassFade, color: Color): Brush = when (fade) {
    GlassFade.None -> SolidColor(color)
    GlassFade.Bottom -> Brush.verticalGradient(0f to color, .5f to color, 1f to Color.Transparent)
    GlassFade.Top -> Brush.verticalGradient(0f to Color.Transparent, .5f to color, 1f to color)
}

@Composable
internal fun rememberTopFade(listState: LazyListState): Float {
    val distance = with(LocalDensity.current) { TopFadeDistance.toPx() }
    return remember(listState, distance) {
        derivedStateOf {
            val offset = if (listState.firstVisibleItemIndex > 0) distance else listState.firstVisibleItemScrollOffset.toFloat()
            (offset / distance).coerceIn(0f, 1f)
        }
    }.value
}

@Composable
internal fun rememberTopFade(scroll: ScrollState): Float {
    val distance = with(LocalDensity.current) { TopFadeDistance.toPx() }
    return remember(scroll, distance) {
        derivedStateOf { (scroll.value / distance).coerceIn(0f, 1f) }
    }.value
}

@Composable
internal fun rememberBackToTop(listState: LazyListState): Boolean {
    val nearTop = with(LocalDensity.current) { TopFadeDistance.toPx() }
    var shown by remember(listState) { mutableStateOf(listState.backToTopChange(nearTop) == true) }
    LaunchedEffect(listState, nearTop) {
        snapshotFlow { listState.backToTopChange(nearTop) }.filterNotNull().collect { shown = it }
    }
    return shown
}

private fun LazyListState.backToTopChange(nearTop: Float): Boolean? = when {
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset < nearTop -> false
    firstVisibleItemIndex >= layoutInfo.visibleItemsInfo.size -> true
    else -> null
}

@Composable
internal fun Modifier.memaoEdgeFade(topBar: Dp, bottomEdge: Dp = 0.dp, topReveal: Float = 1f): Modifier {
    val density = LocalDensity.current
    val top = with(density) { topBar.toPx() }
    val bottom = with(density) { bottomEdge.toPx() }
    val band = with(density) { EdgeFadeBand.toPx() }
    val reveal = topReveal.coerceIn(0f, 1f)
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val height = size.height
        if (height <= 0f) return@drawWithContent
        val rest = 1f - (1f - EdgeFadeRest) * reveal
        val edge = 1f - reveal
        val stops = ArrayList<Pair<Float, Float>>(8)
        stops.add(0f to edge)
        if (top > 0f) {
            val zone = top.coerceAtMost(height)
            stops.add((zone * .4f / height) to edge)
            stops.add((zone / height) to rest)
            stops.add(((zone + band * reveal) / height).coerceAtMost(1f) to 1f)
        }
        if (bottom > 0f) {
            val zone = bottom.coerceAtMost(height)
            stops.add(((height - zone - band) / height).coerceAtLeast(0f) to 1f)
            stops.add(((height - zone) / height) to EdgeFadeRest)
            stops.add(1f to 0f)
        } else {
            stops.add(1f to 1f)
        }
        val ordered = stops.sortedBy { it.first }
        val positions = ArrayList<Float>(ordered.size)
        val colors = ArrayList<Color>(ordered.size)
        for ((position, alpha) in ordered) {
            val clamped = position.coerceIn(0f, 1f).coerceAtLeast(positions.lastOrNull() ?: 0f)
            if (positions.isNotEmpty() && clamped == positions.last()) {
                colors[colors.lastIndex] = Color.Black.copy(alpha = alpha)
            } else {
                positions.add(clamped)
                colors.add(Color.Black.copy(alpha = alpha))
            }
        }
        drawRect(Brush.verticalGradient(*positions.zip(colors).toTypedArray()), blendMode = BlendMode.DstIn)
    }
}

private val TopFadeDistance = 48.dp
internal val EdgeFadeBand = 36.dp
internal val EdgeFadeRest = .3f

internal fun dockFadeInset(bottomClearance: Dp): Dp =
    if (bottomClearance > 0.dp) bottomClearance - EdgeFadeBand - 8.dp else 0.dp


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
    val content = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    return remember(content, blurred) { GlassBackdrop(content, blurred) }
}

internal class GlassBackdrop(private val content: GraphicsLayer, private val blurred: GraphicsLayer) {
    private var origin by mutableStateOf(Offset.Zero)

    fun source(): Modifier = Modifier
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val radius = 24.dp.toPx()
            blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            onDrawWithContent {
                content.record { this@onDrawWithContent.drawContent() }
                blurred.record { drawLayer(content) }
                drawLayer(content)
            }
        }

    @Composable
    fun surface(): Modifier {
        var position by remember { mutableStateOf(Offset.Zero) }
        return Modifier
            .onGloballyPositioned { position = it.positionInRoot() }
            .drawBehind {
                val offset = origin - position
                translate(offset.x, offset.y) { drawLayer(blurred) }
            }
    }
}

@Composable
internal fun Modifier.memaoAtmosphere(): Modifier {
    val colors = LocalMemaoColors.current
    return drawBehind { drawAtmosphere(colors) }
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
