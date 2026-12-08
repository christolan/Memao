package com.xiaojiwei.memao.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.xiaojiwei.memao.model.ThemePalette

@Immutable
data class MemaoActionColors(
    val fill: Color,
    val selected: Color,
    val content: Color,
    val floatingTop: Color = fill,
    val floatingBottom: Color = fill,
    val floatingEdge: Color = Color.Transparent,
    val inlineContent: Color = content,
)

@Immutable
data class MemaoColors(
    val background: Color, val ink: Color, val secondary: Color, val divider: Color,
    val soft: Color, val strong: Color, val onStrong: Color, val danger: Color,
    val memoMetadata: Color,
    val field: Color, val fieldLight: Color, val glass: Color, val glassContent: Color, val glassBorder: Color,
    val orbWarm: Color, val orbCool: Color, val orbMist: Color,
    val action: MemaoActionColors = MemaoActionColors(strong, strong, onStrong, inlineContent = ink),
)
val LightColors = MemaoColors(
    Color(0xFFFFFFFF), Color(0xFF242629), Color(0xFF6B7076), Color(0xFFE9EBED),
    Color(0xFFF4F5F6), Color(0xFF202327), Color.White, Color(0xFFA12D34),
    memoMetadata = Color(0xFF5D6268),
    field = Color(0xFFE5E3DE),
    fieldLight = Color(0xFFF4EAD8),
    glass = Color.White.copy(alpha = 0.52f),
    glassContent = Color.White.copy(alpha = 0.72f),
    glassBorder = Color.White.copy(alpha = 0.74f),
    orbWarm = Color(0xFFF0C9A8),
    orbCool = Color(0xFFB7D4C4),
    orbMist = Color(0xFFC9D4EA),
)
val DarkColors = MemaoColors(
    Color(0xFF171819), Color(0xFFECEEEF), Color(0xFFA9AFB5), Color(0xFF34373B),
    Color(0xFF222529), Color(0xFFE7EAEE), Color(0xFF1B1E21), Color(0xFFF2A5AB),
    memoMetadata = Color(0xFFB3B8BE),
    field = Color(0xFF101214),
    fieldLight = Color(0xFF211C19),
    glass = Color.White.copy(alpha = 0.10f),
    glassContent = Color(0xFF222529).copy(alpha = 0.88f),
    glassBorder = Color.White.copy(alpha = 0.14f),
    orbWarm = Color(0xFF3A2E28),
    orbCool = Color(0xFF1E3330),
    orbMist = Color(0xFF243044),
)
val LocalMemaoColors = staticCompositionLocalOf { LightColors }

private val SpringLight = MemaoActionColors(
    fill = Color(0xFFC9DFD2), selected = Color(0xFFDFEAE3), content = Color(0xFF203A31),
    floatingTop = Color(0xFFDBE9DF), floatingBottom = Color(0xFFBBD5C7), floatingEdge = Color(0xFFF6FFFA),
)

private val SpringDark = MemaoActionColors(
    fill = Color(0xFF345349), selected = Color(0xFF263E36), content = Color(0xFFEDF5EE),
    floatingTop = Color(0xFF3A584E), floatingBottom = Color(0xFF29453D), floatingEdge = Color(0xFF75998A),
)

private val AutumnLight = MemaoActionColors(
    fill = Color(0xFFEDC29A), selected = Color(0xFFF2DDC5), content = Color(0xFF452B20),
    floatingTop = Color(0xFFF8E0BF), floatingBottom = Color(0xFFE7B58B), floatingEdge = Color(0xFFFFF5E7),
)

private val AutumnDark = MemaoActionColors(
    fill = Color(0xFF704833), selected = Color(0xFF492F24), content = Color(0xFFFFF0DF),
    floatingTop = Color(0xFF85563E), floatingBottom = Color(0xFF603C2C), floatingEdge = Color(0xFFB77F5E),
)

internal fun memaoColors(dark: Boolean, palette: ThemePalette): MemaoColors {
    val base = if (dark) DarkColors else LightColors
    return when (palette) {
        ThemePalette.SPRING -> base.copy(action = if (dark) SpringDark else SpringLight)
        ThemePalette.AUTUMN -> base.copy(action = if (dark) AutumnDark else AutumnLight)
        ThemePalette.DEFAULT -> base
    }
}
