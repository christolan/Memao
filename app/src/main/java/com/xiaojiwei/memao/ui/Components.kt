package com.xiaojiwei.memao.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xiaojiwei.memao.R
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner

@Composable
fun MmIconButton(icon: MmIcon, label: String, enabled: Boolean = true, danger: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalMemaoColors.current
    Box(modifier.size(48.dp).alpha(if(enabled) 1f else .35f).clip(MmCorner.circle)
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick).semantics { contentDescription=label }, contentAlignment=Alignment.Center) {
        LineIcon(icon,tint=if(danger)c.danger else c.ink)
    }
}

@Composable
fun MmButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, danger: Boolean = false, icon: MmIcon? = null, selected: Boolean = false) {
    val c = LocalMemaoColors.current
    val shape = MmCorner.control
    val surface = when {
        selected -> Modifier.background(c.action.selected)
        primary -> Modifier.background(c.action.fill)
        danger -> Modifier.background(c.dangerFill)
        else -> Modifier.background(c.soft).border(1.dp, c.divider, shape)
    }
    Row(modifier.heightIn(min=48.dp).alpha(if(enabled)1f else .4f).clip(shape)
        .then(surface)
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(horizontal=14.dp,vertical=10.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        val color=when {
            selected -> c.action.selectedContent
            primary -> c.action.content
            danger -> c.onDanger
            else -> c.ink
        }
        if(icon!=null){LineIcon(icon,tint=color);if(label.isNotBlank())Spacer(Modifier.width(8.dp))}
        if(label.isNotBlank())Text(label,color=color,fontSize=14.sp,fontWeight=if(primary||selected||danger)FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
fun MmField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    error: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailing: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    inputTag: String? = null,
    enabled: Boolean = true,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    inputModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    shape: Shape = MmCorner.control,
) {
    val c = LocalMemaoColors.current
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        if(label.isNotBlank()){Text(label,color=c.secondary,style=MaterialTheme.typography.bodySmall);Spacer(Modifier.height(8.dp))}
        Row(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(c.background)
                .border(if (focused && error == null) 1.5.dp else 1.dp, if (error != null) c.danger else if (focused) c.action.focus else c.divider, shape)
                .padding(start = if (leading == null) 12.dp else 4.dp, end = if (trailing == null) 12.dp else 4.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            leading?.invoke()
            BasicTextField(
                value,
                onValueChange,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    .then(if (inputTag != null) Modifier.testTag(inputTag) else Modifier)
                    .then(inputModifier)
                    .onFocusChanged { focused = it.isFocused }
                    .padding(vertical = 10.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = c.ink,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                ),
                singleLine = singleLine,
                enabled = enabled,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                cursorBrush = SolidColor(c.ink),
                decorationBox = { inner ->
                    Box(contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                        if (value.isEmpty()) Text(placeholder, color = c.secondary, fontSize = 14.sp, lineHeight = 22.sp)
                        inner()
                    }
                },
            )
            trailing?.invoke()
        }
        if(error!=null){Spacer(Modifier.height(6.dp));Text(error,color=c.danger,style=MaterialTheme.typography.bodySmall)}
    }
}

@Composable
fun MmRule() { Box(Modifier.fillMaxWidth().height(1.dp).background(LocalMemaoColors.current.divider)) }

@Composable
internal fun MemaoBrandTitle(
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    iconSize: Dp = 24.dp,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemaoAppIcon(iconSize)
        Text(stringResource(R.string.app_name), color = LocalMemaoColors.current.ink, style = style)
    }
}

@Composable
private fun MemaoAppIcon(size: Dp) {
    Box(
        modifier = Modifier.size(size).background(
            colorResource(R.color.memao_brand_background),
            MmCorner.brand,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_memao_brand_mark),
            contentDescription = null,
            modifier = Modifier.size(size * 0.6f),
        )
    }
}

internal val TabBarControlHeight = 44.dp
internal val TabHorizontalInset = 12.dp
private val TitleSlotWidth = 26.dp
private val TitleSlotIconSize = 18.dp
private const val TitleSlotMillis = 200

@Composable
fun MmGlassIcon(icon: MmIcon, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, size: Dp = 52.dp, onClick: () -> Unit) {
    val colors = LocalMemaoColors.current
    Box(
        modifier.size(size).memaoFloatingGlass(MmCorner.circle)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (danger) colors.danger else colors.ink
        LineIcon(icon, tint = tint.copy(alpha = if (enabled) 1f else .35f))
    }
}

@Composable
fun MmTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    compact: Boolean = onBack == null,
    notice: Boolean = false,
    onBackToTop: (() -> Unit)? = null,
    titleAction: @Composable RowScope.() -> Unit = {},
    floatingAction: @Composable BoxScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val height = if (compact) TabBarControlHeight else 52.dp
    val noticeWidth by animateDpAsState(if (notice) TitleSlotWidth else 0.dp, tween(TitleSlotMillis))
    val backToTopWidth by animateDpAsState(if (onBackToTop != null) TitleSlotWidth else 0.dp, tween(TitleSlotMillis))
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 10.dp).testTag("pageTopBar")) {
        if (compact) {
            Layout(
                content = {
                    if (onBack != null) MmGlassIcon(MmIcon.BACK, "返回", size = height, onClick = onBack)
                    TitleCapsule(
                        title, compact, onBack == null, notice, noticeWidth,
                        onBackToTop = onBackToTop, backToTopWidth = backToTopWidth, titleAction = titleAction,
                    )
                    Box { floatingAction() }
                    Row { actions() }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = TabHorizontalInset),
            ) { children, constraints ->
                val width = constraints.maxWidth
                val gap = 8.dp.roundToPx()
                val offset = if (onBack != null) 1 else 0
                val leading = children.take(offset).firstOrNull()?.measure(Constraints())
                val capsule = children[offset]
                var remaining = width - (leading?.let { it.width + gap } ?: 0)
                val base = capsule.maxIntrinsicWidth(Constraints.Infinity) - noticeWidth.roundToPx() - backToTopWidth.roundToPx()
                val trailing = children.drop(offset + 1).reversed().mapIndexed { index, measurable ->
                    val gaps = (children.size - offset - 1 - index) * gap
                    measurable.measure(Constraints(maxWidth = (remaining - gaps - base).coerceAtLeast(0)))
                        .also { remaining -= it.width + gap }
                }
                val capsulePlaceable = capsule.measure(Constraints(maxWidth = remaining.coerceAtLeast(0)))
                val rowHeight = maxOf(height.roundToPx(), leading?.height ?: 0, capsulePlaceable.height, trailing.maxOf { it.height })
                layout(width, rowHeight) {
                    var start = 0
                    leading?.let {
                        it.placeRelative(0, (rowHeight - it.height) / 2)
                        start = it.width + gap
                    }
                    capsulePlaceable.placeRelative(start, (rowHeight - capsulePlaceable.height) / 2)
                    var end = width
                    trailing.forEach {
                        end -= it.width
                        it.placeRelative(end, (rowHeight - it.height) / 2)
                        end -= gap
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onBack != null) MmGlassIcon(MmIcon.BACK, "返回", size = height, onClick = onBack)
                TitleCapsule(title, compact, onBack == null, notice, 0.dp, Modifier.weight(1f), titleAction = titleAction)
                actions()
            }
        }
    }
}

@Composable
private fun TitleCapsule(
    title: String,
    compact: Boolean,
    branded: Boolean,
    notice: Boolean,
    noticeWidth: Dp,
    modifier: Modifier = Modifier,
    onBackToTop: (() -> Unit)? = null,
    backToTopWidth: Dp = 0.dp,
    titleAction: @Composable RowScope.() -> Unit,
) {
    val colors = LocalMemaoColors.current
    Row(
        modifier.heightIn(min = if (compact) TabBarControlHeight else 52.dp)
            .memaoFloatingGlass(MmCorner.circle)
            .then(if (onBackToTop != null) Modifier.clickable(role = Role.Button, onClickLabel = "返回顶部", onClick = onBackToTop) else Modifier)
            .padding(start = if (compact) 12.dp else 14.dp, end = if (compact) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (branded) {
            Image(
                painter = painterResource(R.drawable.ic_memao_brand_mark),
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                colorFilter = ColorFilter.tint(colors.ink),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            title,
            (if (compact) Modifier else Modifier.weight(1f)).testTag("pageTitle"),
            color = colors.ink,
            fontSize = if (compact) 16.sp else 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        titleAction()
        if (compact) TitleSlot(noticeWidth, MmIcon.CHECK, colors.positive, Modifier.semantics { if (notice) contentDescription = "已保存" })
        TitleSlot(backToTopWidth, MmIcon.BACK_TO_TOP, colors.ink)
    }
}

@Composable
private fun TitleSlot(width: Dp, icon: MmIcon, tint: Color, modifier: Modifier = Modifier) {
    Box(modifier.width(width).clipToBounds(), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.padding(start = 8.dp)) { LineIcon(icon, Modifier.size(TitleSlotIconSize), tint = tint) }
    }
}

@Composable
internal fun MmFilterChip(
    label: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    clearDescription: String = "清除筛选，展示全部笔记",
) {
    val c=LocalMemaoColors.current
    Box(modifier.heightIn(min=48.dp)
        .clickable(role=Role.Button,onClickLabel=clearDescription,onClick=onClear)
        .semantics {contentDescription="$label，$clearDescription"},contentAlignment=Alignment.CenterStart) {
        Row(Modifier.border(1.dp,c.divider,MmCorner.circle).padding(horizontal=10.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f,fill=false),color=c.ink,style=MaterialTheme.typography.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
            Spacer(Modifier.width(6.dp))
            LineIcon(MmIcon.CLOSE,Modifier.size(14.dp),c.secondary)
        }
    }
}

@Composable
fun MmEmpty(title: String, message: String, modifier: Modifier = Modifier, icon: MmIcon = MmIcon.NOTES, action: (@Composable () -> Unit)? = null) {
    val c=LocalMemaoColors.current
    Column(modifier.fillMaxSize().padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        LineIcon(icon,Modifier.size(MmIconSize.Empty),c.secondary);Spacer(Modifier.height(20.dp))
        Text(title,color=c.ink,style=MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp));Text(message,color=c.secondary,style=MaterialTheme.typography.bodySmall)
        if(action!=null){Spacer(Modifier.height(24.dp));action()}
    }
}

@Composable
fun DialogHeaderAction(
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val c = LocalMemaoColors.current
    Box(
        Modifier.heightIn(min = 32.dp)
            .alpha(if (enabled) 1f else .4f)
            .clip(MmCorner.widget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (danger) c.danger else c.secondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun DialogActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val c = LocalMemaoColors.current
    val shape = MmCorner.widget
    val surface = when {
        !enabled -> Modifier.background(c.soft)
        danger -> Modifier.background(c.dangerFill)
        primary -> Modifier.background(c.action.fill)
        else -> Modifier.background(c.soft).border(1.dp, c.divider, shape)
    }
    val foreground = when {
        !enabled -> c.secondary
        danger -> c.onDanger
        primary -> c.action.content
        else -> c.ink
    }
    Box(
        modifier.heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else .65f)
            .clip(shape)
            .then(surface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = foreground,
            fontSize = 14.sp,
            fontWeight = if (primary || danger) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MmDialog(
    title: String,
    message: String = "",
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit = onDismiss,
    cancelLabel: String = "取消",
    danger: Boolean = false,
    confirmEnabled: Boolean = true,
    maxWidth: Dp = 400.dp,
    headerAction: (@Composable () -> Unit)? = null,
    body: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = LocalMemaoColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .imePadding()
                .memaoFloatingGlass(MmCorner.panel)
                .padding(16.dp),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            title,
                            Modifier.weight(1f),
                            color = c.ink,
                            fontSize = 18.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        headerAction?.invoke()
                    }
                    if (message.isNotBlank()) {
                        Text(
                            message,
                            color = c.secondary,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                        )
                    }
                }
                if (body != null) {
                    Spacer(Modifier.height(16.dp))
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = body,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogActionButton(
                    label = cancelLabel,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                )
                DialogActionButton(
                    label = confirmLabel,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    primary = !danger,
                    danger = danger,
                    enabled = confirmEnabled,
                )
            }
        }
    }
}
