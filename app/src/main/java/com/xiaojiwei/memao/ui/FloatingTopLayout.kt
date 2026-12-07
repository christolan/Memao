package com.xiaojiwei.memao.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Dp

@Composable
internal fun FloatingTopLayout(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val bar = subcompose("bar") { Box { topBar() } }.single()
            .measure(constraints.copy(minHeight = 0))
        val body = subcompose("body") { Box { content(bar.height.toDp()) } }.single()
            .measure(constraints)
        layout(body.width, body.height) {
            body.placeRelative(0, 0)
            bar.placeRelative(0, 0)
        }
    }
}
