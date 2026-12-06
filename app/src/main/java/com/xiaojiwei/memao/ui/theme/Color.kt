package com.xiaojiwei.memao.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MemaoColors(
    val background: Color, val ink: Color, val secondary: Color, val divider: Color,
    val soft: Color, val strong: Color, val onStrong: Color, val danger: Color,
    val memoMetadata: Color,
    val field: Color, val glass: Color, val glassContent: Color, val glassBorder: Color,
    val orbWarm: Color, val orbCool: Color, val orbMist: Color,
    val onField: Color,
)
val LightColors = MemaoColors(
    Color(0xFFFFFFFF), Color(0xFF242629), Color(0xFF6B7076), Color(0xFFE9EBED),
    Color(0xFFF4F5F6), Color(0xFF202327), Color.White, Color(0xFFA12D34),
    memoMetadata = Color(0xFF5D6268),
    field = Color(0xFFE5E3DE),
    glass = Color.White.copy(alpha = 0.55f),
    glassContent = Color.White.copy(alpha = 0.78f),
    glassBorder = Color.White.copy(alpha = 0.74f),
    orbWarm = Color(0xFFF0C9A8),
    orbCool = Color(0xFFB7D4C4),
    orbMist = Color(0xFFC9D4EA),
    onField = Color(0xFF2E3338),
)
val DarkColors = MemaoColors(
    Color(0xFF171819), Color(0xFFECEEEF), Color(0xFFA9AFB5), Color(0xFF34373B),
    Color(0xFF222529), Color(0xFFE7EAEE), Color(0xFF1B1E21), Color(0xFFF2A5AB),
    memoMetadata = Color(0xFFB3B8BE),
    field = Color(0xFF101214),
    glass = Color.White.copy(alpha = 0.10f),
    glassContent = Color(0xFF222529).copy(alpha = 0.88f),
    glassBorder = Color.White.copy(alpha = 0.14f),
    orbWarm = Color(0xFF3A2E28),
    orbCool = Color(0xFF1E3330),
    orbMist = Color(0xFF243044),
    onField = Color(0xFFE4E8EC),
)
val LocalMemaoColors = staticCompositionLocalOf { LightColors }
