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
    val selectedContent: Color = content,
    val focus: Color = selected,
    val floatingTop: Color = fill,
    val floatingBottom: Color = fill,
    val floatingEdge: Color = Color.Transparent,
)

@Immutable
data class MemaoColors(
    val background: Color,
    val ink: Color,
    val secondary: Color,
    val divider: Color,
    val soft: Color,
    val strong: Color,
    val onStrong: Color,
    val danger: Color,
    val positive: Color,
    val memoMetadata: Color,
    val field: Color,
    val fieldLight: Color,
    val glass: Color,
    val glassContent: Color,
    val glassBorder: Color,
    val orbWarm: Color,
    val orbCool: Color,
    val orbMist: Color,
    val action: MemaoActionColors,
    val tagFill: Color,
    val glassBottom: Color = glass.copy(alpha = glass.alpha * 0.86f),
    val glassContentBottom: Color = glassContent.copy(alpha = glassContent.alpha * 0.94f),
    val glassFloating: Color = glassContent,
    val glassFade: Color = glassFloating.copy(alpha = .35f),
    val glassRim: Color = Color.Black.copy(alpha = .08f),
    val glassShadow: Color = Color.Black.copy(alpha = .10f),
    val dangerFill: Color = danger,
    val onDanger: Color = Color.White,
    val diffAddedFill: Color = Color(0xFFE6F7ED),
    val diffRemovedFill: Color = Color(0xFFFEEBEC),
    val toastRim: Color = Color(0x1AFFFFFF),
    val toastShadow: Color = Color(0x2E21201C),
    val toastShadowNear: Color = Color(0x1F21201C),
)

val LightColors = MemaoColors(
    background = Color(0xFFFDFDFC),
    ink = Color(0xFF21201C),
    secondary = Color(0xFF63635E),
    divider = Color(0xFFDAD9D6),
    soft = Color(0xFFF1F0EF),
    strong = Color(0xFF21201C),
    onStrong = Color(0xFFFDFDFC),
    danger = Color(0xFFCE2C31),
    positive = Color(0xFF208368),
    memoMetadata = Color(0xFF63635E),
    field = Color(0xFFFDFDFC),
    fieldLight = Color(0xFFFFEFD6),
    glass = Color(0xE8F9F9F8),
    glassContent = Color(0xF5F9F9F8),
    glassBorder = Color(0xC7FFFFFF),
    orbWarm = Color(0xFFFFEFD6),
    orbCool = Color(0xFFE6F7ED),
    orbMist = Color(0xFFF1F0EF),
    action = MemaoActionColors(
        fill = Color(0xFF21201C),
        selected = Color(0xFFE2E1DE),
        content = Color(0xFFFDFDFC),
        selectedContent = Color(0xFF21201C),
        focus = Color(0xFFBCBBB5),
    ),
    tagFill = Color(0xFFE9E8E6),
    glassRim = Color(0x1421201C),
    glassShadow = Color(0x1A21201C),
    glassBottom = Color(0xCCF9F9F8),
    glassContentBottom = Color(0xE0F9F9F8),
    glassFloating = Color(0xFAF9F9F8),
    dangerFill = Color(0xFFE5484D),
)

val DarkColors = MemaoColors(
    background = Color(0xFF111110),
    ink = Color(0xFFEEEEEC),
    secondary = Color(0xFFB5B3AD),
    divider = Color(0xFF3B3A37),
    soft = Color(0xFF222221),
    strong = Color(0xFFEEEEEC),
    onStrong = Color(0xFF111110),
    danger = Color(0xFFFF9592),
    positive = Color(0xFF1FD8A4),
    memoMetadata = Color(0xFFB5B3AD),
    field = Color(0xFF111110),
    fieldLight = Color(0xFF331E0B),
    glass = Color(0xE0191918),
    glassContent = Color(0xF2191918),
    glassBorder = Color(0x2EFFFFFF),
    orbWarm = Color(0xFF331E0B),
    orbCool = Color(0xFF0F2E22),
    orbMist = Color(0xFF222221),
    action = MemaoActionColors(
        fill = Color(0xFFEEEEEC),
        selected = Color(0xFF31312E),
        content = Color(0xFF111110),
        selectedContent = Color(0xFFEEEEEC),
        focus = Color(0xFF62605B),
    ),
    tagFill = Color(0xFF2A2A28),
    glassRim = Color(0x24FFFFFF),
    glassShadow = Color(0x66000000),
    glassBottom = Color(0xC7191918),
    glassContentBottom = Color(0xE6191918),
    glassFloating = Color(0xF7191918),
    dangerFill = Color(0xFFE5484D),
    diffAddedFill = Color(0xFF0F2E22),
    diffRemovedFill = Color(0xFF3B1219),
    toastRim = Color(0x1421201C),
    toastShadow = Color(0x66000000),
    toastShadowNear = Color(0x4D000000),
)

val LocalMemaoColors = staticCompositionLocalOf { LightColors }

private val SpringLight = MemaoActionColors(
    fill = Color(0xFF208368),
    selected = Color(0xFFC3E9D7),
    content = Color(0xFFFFFFFF),
    selectedContent = Color(0xFF1D3B31),
    focus = Color(0xFF56BA9F),
)

private val SpringDark = MemaoActionColors(
    fill = Color(0xFF29A383),
    selected = Color(0xFF114837),
    content = Color(0xFF111110),
    selectedContent = Color(0xFFADF0D4),
    focus = Color(0xFF2A7E68),
)

private val AutumnLight = MemaoActionColors(
    fill = Color(0xFFCC4E00),
    selected = Color(0xFFFFD19A),
    content = Color(0xFFFFFFFF),
    selectedContent = Color(0xFF582D1D),
    focus = Color(0xFFEC9455),
)

private val AutumnDark = MemaoActionColors(
    fill = Color(0xFFF76B15),
    selected = Color(0xFF562800),
    content = Color(0xFF111110),
    selectedContent = Color(0xFFFFE0C2),
    focus = Color(0xFFA35829),
)

internal fun memaoColors(dark: Boolean, palette: ThemePalette): MemaoColors {
    val base = if (dark) DarkColors else LightColors
    return when (palette) {
        ThemePalette.SPRING -> base.copy(action = if (dark) SpringDark else SpringLight)
        ThemePalette.AUTUMN -> base.copy(action = if (dark) AutumnDark else AutumnLight)
        ThemePalette.DEFAULT -> base
    }
}
