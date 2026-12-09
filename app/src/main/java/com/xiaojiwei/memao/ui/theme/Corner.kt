package com.xiaojiwei.memao.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val widgetRadius = 12.dp
private val controlRadius = 16.dp
private val rowRadius = 20.dp
private val cardRadius = 22.dp
private val panelRadius = 28.dp
private const val brandPercent = 25

object MmCorner {
    val widget: Shape = RoundedCornerShape(widgetRadius)
    val control: Shape = RoundedCornerShape(controlRadius)
    val row: Shape = RoundedCornerShape(rowRadius)
    val card: Shape = RoundedCornerShape(cardRadius)
    val panel: Shape = RoundedCornerShape(panelRadius)
    val circle: Shape = CircleShape
    val none: Shape = RectangleShape
    val brand: Shape = RoundedCornerShape(percent = brandPercent)
    val panelTop: Shape = RoundedCornerShape(topStart = panelRadius, topEnd = panelRadius)
    val widgetBottomStart: Shape = RoundedCornerShape(bottomStart = widgetRadius)
}
