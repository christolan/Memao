package com.xiaojiwei.memao.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.domain.DomainRules
import com.xiaojiwei.memao.model.NoteTemplate
import com.xiaojiwei.memao.model.newUid
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import kotlinx.coroutines.delay

private val BubbleMaxWidth = 280.dp
private val BubbleSpacing = 10.dp
private val BubbleRise = 24.dp
private const val BubbleStaggerMs = 45
private const val BubbleFadeMs = 180
private const val BubbleExitMs = 120

@Composable
internal fun TemplatesPage(vm: MemaoViewModel, modifier: Modifier = Modifier) {
    val colors = LocalMemaoColors.current
    val templates = vm.state.templates
    var editing by remember { mutableStateOf<NoteTemplate?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NoteTemplate?>(null) }

    FloatingTopLayout(modifier.fillMaxSize(), topBar = {
        MmTopBar("笔记模板", vm::back, compact = true, actions = {
            MmGlassIcon(MmIcon.PLUS, "添加模板", Modifier.testTag("addTemplate"), size = TabBarControlHeight) { creating = true }
        })
    }) { topInset ->
        SettingsDetailContent(topInset) {
            if (templates.isEmpty()) {
                SettingsPanel {
                    Text("还没有模板", color = colors.ink, style = MaterialTheme.typography.titleMedium)
                    Text("添加后，长按首页的加号可以用模板快速创建小记。", color = colors.secondary, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                SettingsPanel {
                    templates.forEachIndexed { index, template ->
                        if (index > 0) MmRule()
                        Column(
                            Modifier.fillMaxWidth().clip(MmCorner.row).testTag("template:${template.id}")
                                .clickable(role = Role.Button) { editing = template }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(template.name, color = colors.ink, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                template.content, color = colors.secondary, style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        TemplateEditorDialog(
            editing,
            onDismiss = { creating = false; editing = null },
            onSave = { template -> creating = false; editing = null; vm.saveTemplate(template) },
            onDelete = { template -> editing = null; deleting = template },
        )
    }
    deleting?.let { template ->
        MmDialog(
            title = "删除这个模板？",
            message = "已经创建的小记不受影响。",
            onDismiss = { deleting = null },
            confirmLabel = "删除模板",
            danger = true,
            onConfirm = { deleting = null; vm.deleteTemplate(template) },
        )
    }
}

@Composable
private fun TemplateEditorDialog(
    template: NoteTemplate?,
    onDismiss: () -> Unit,
    onSave: (NoteTemplate) -> Unit,
    onDelete: (NoteTemplate) -> Unit,
) {
    val colors = LocalMemaoColors.current
    var name by remember(template?.id) { mutableStateOf(template?.name.orEmpty()) }
    var content by remember(template?.id) { mutableStateOf(template?.content.orEmpty()) }
    MmDialog(
        title = if (template == null) "添加模板" else "编辑模板",
        onDismiss = onDismiss,
        confirmLabel = "保存",
        confirmEnabled = name.isNotBlank() && content.isNotBlank(),
        maxWidth = 420.dp,
        headerAction = template?.let { existing ->
            { DialogHeaderAction("删除", onClick = { onDelete(existing) }, danger = true) }
        },
        onConfirm = { onSave(NoteTemplate(template?.id ?: newUid(), name.trim(), content)) },
    ) {
        MmField(
            value = name,
            onValueChange = { name = it },
            label = "名称",
            modifier = Modifier.fillMaxWidth(),
            placeholder = "例如：每日回顾",
            inputTag = "templateName",
            shape = MmCorner.widget,
        )
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MmField(
                value = content,
                onValueChange = { content = it },
                label = "内容",
                modifier = Modifier.fillMaxWidth(),
                placeholder = "写下模板正文",
                singleLine = false,
                inputTag = "templateContent",
                inputModifier = Modifier.heightIn(min = 104.dp),
                shape = MmCorner.widget,
            )
            Text(
                "创建时会把 {YYYY} {MM} {DD} 替换为当天日期。",
                color = colors.secondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
internal fun TemplateBubbleOverlay(
    open: Boolean,
    templates: List<NoteTemplate>,
    onDismiss: () -> Unit,
    onPick: (NoteTemplate) -> Unit,
    onManage: () -> Unit,
) {
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) mounted = true else { delay(BubbleExitMs + 40L); mounted = false }
    }
    if (!mounted) return
    Box(Modifier.fillMaxSize().testTag("templateBubbles")) {
        if (open) {
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "收起模板",
                    onClick = onDismiss,
                ),
            )
        }
        Column(
            Modifier.align(Alignment.BottomEnd)
                .padding(end = TabHorizontalInset, bottom = DockBottomInset + DockButtonSize + 12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(BubbleSpacing),
        ) {
            if (templates.isEmpty()) {
                TemplateBubble(open, 0, "还没有模板 · 去设置添加", onManage)
            } else {
                templates.asReversed().forEachIndexed { index, template ->
                    TemplateBubble(open, templates.size - 1 - index, DomainRules.renderTemplate(template.content)) { onPick(template) }
                }
            }
        }
    }
}

@Composable
private fun TemplateBubble(open: Boolean, order: Int, content: String, onClick: () -> Unit) {
    val colors = LocalMemaoColors.current
    val rise = with(LocalDensity.current) { BubbleRise.roundToPx() }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) { delay(order * BubbleStaggerMs.toLong()); shown = true } else shown = false
    }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(if (shown) BubbleFadeMs else BubbleExitMs),
        label = "templateBubbleAlpha",
    )
    val offset by animateFloatAsState(
        targetValue = if (shown) 0f else 1f,
        animationSpec = if (shown) spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        else tween(BubbleExitMs),
        label = "templateBubbleOffset",
    )
    Box(
        Modifier.widthIn(max = BubbleMaxWidth).heightIn(min = 44.dp)
            .graphicsLayer { this.alpha = alpha; translationY = offset * rise }
            .memaoFloatingGlass(MmCorner.circle)
            .clickable(enabled = open && shown, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            content, color = colors.ink, fontSize = 14.sp, lineHeight = 20.sp,
            fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
