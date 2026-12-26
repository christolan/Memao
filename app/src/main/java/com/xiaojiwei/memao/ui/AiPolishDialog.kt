package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.ai.AiTagPlanner
import com.xiaojiwei.memao.ai.DiffChunk
import com.xiaojiwei.memao.ai.DiffOp
import com.xiaojiwei.memao.ai.TagInsertion
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner

private const val AI_TAG_ANNOTATION = "ai_added_tag"
private val AiTagHeight = 22.sp
private val AiTagHorizontalPadding = 7.sp
private val AiTagContentGap = 4.sp
private val AiTagCloseIconSize = 10.sp

sealed interface AiPolishState {
    data object Unconfigured : AiPolishState
    data object Loading : AiPolishState
    data object NoChange : AiPolishState
    data class Preview(
        val original: String,
        val polishedBody: String,
        val chunks: List<DiffChunk>,
        val tagInsertions: List<TagInsertion> = emptyList(),
        val dismissedTagIds: Set<String> = emptySet(),
    ) : AiPolishState {
        val activeInsertions: List<TagInsertion>
            get() = tagInsertions.filter { it.id !in dismissedTagIds }

        val finalText: String
            get() = AiTagPlanner.render(polishedBody, tagInsertions, dismissedTagIds)

        val hasChanges: Boolean
            get() = finalText != original
    }
    data class Error(val message: String) : AiPolishState
}

@Composable
internal fun AiPolishDialog(
    state: AiPolishState,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissTag: (String) -> Unit = {},
) {
    val c = LocalMemaoColors.current
    when (state) {
        AiPolishState.Unconfigured -> MmDialog(
            title = "先配置 AI 接口",
            message = "填写 DeepSeek API Key 或 OpenAI 兼容接口后即可使用 AI 优化排版。当前草稿会自动保留。",
            onDismiss = onDismiss,
            confirmLabel = "去设置",
            onConfirm = onOpenSettings,
        )

        AiPolishState.Loading -> MmDialog(
            title = "AI 优化排版",
            onDismiss = onDismiss,
            confirmLabel = "应用",
            confirmEnabled = false,
            onConfirm = {},
        ) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 24.dp).testTag("aiPolishLoading"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 2.5.dp,
                    color = c.strong,
                    trackColor = c.divider,
                )
                Text("正在优化排版…", color = c.secondary, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }

        AiPolishState.NoChange -> MmDialog(
            title = "AI 优化排版",
            message = "当前排版已很整齐，没有发现需要调整的格式、错别字或可添加标签。",
            onDismiss = onDismiss,
            onCancel = onRetry,
            cancelLabel = "重新生成",
            confirmLabel = "知道了",
            onConfirm = onDismiss,
        )

        is AiPolishState.Preview -> {
            val activeInsertions = remember(state.tagInsertions, state.dismissedTagIds) { state.activeInsertions }
            val annotated = remember(state.chunks, activeInsertions, c) {
                buildDiffAnnotatedString(state.chunks, activeInsertions, c)
            }
            val latestDismissTag by rememberUpdatedState(onDismissTag)
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val bodyStyle = remember {
                TextStyle(
                    fontSize = 14.sp,
                    lineHeight = 24.sp,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                )
            }
            val tagTextStyle = remember(bodyStyle) {
                bodyStyle.copy(fontWeight = FontWeight.Medium, lineHeight = 20.sp)
            }
            val tagContent = remember(activeInsertions, density, c, tagTextStyle) {
                buildMap<String, InlineTextContent> {
                    for (insertion in activeInsertions) {
                        val label = "#${insertion.tag}"
                        val width = with(density) {
                            val textPx = measurer.measure(AnnotatedString(label), tagTextStyle).size.width
                            val totalPx = textPx +
                                AiTagHorizontalPadding.roundToPx() * 2 +
                                AiTagContentGap.roundToPx() +
                                AiTagCloseIconSize.roundToPx() +
                                4.dp.roundToPx()
                            totalPx.toSp()
                        }
                        put(
                            insertion.id,
                            InlineTextContent(Placeholder(width, AiTagHeight, PlaceholderVerticalAlign.TextCenter)) {
                                AiAddedTagChip(label, tagTextStyle)
                            },
                        )
                    }
                }
            }
            val insertionLabels = remember(activeInsertions) {
                activeInsertions.associate { it.id to it.tag }
            }
            var textLayout by remember(annotated) { mutableStateOf<TextLayoutResult?>(null) }
            val overflowTags = remember(annotated) { mutableStateListOf<String>() }
            val tagLinks = remember(annotated) {
                annotated.getStringAnnotations(AI_TAG_ANNOTATION, 0, annotated.length)
            }

            MmDialog(
                title = "AI 优化排版",
                onDismiss = onDismiss,
                confirmLabel = "应用",
                confirmEnabled = state.hasChanges,
                onConfirm = onApply,
                headerAction = { DialogHeaderAction("重新生成", onClick = onRetry) },
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .clip(MmCorner.widget)
                        .background(c.background)
                        .border(1.dp, c.divider, MmCorner.widget)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                        .testTag("aiDiffContent"),
                ) {
                    Text(
                        text = annotated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(annotated, tagLinks) {
                                detectTapGestures { point ->
                                    val layout = textLayout ?: return@detectTapGestures
                                    val hit = tagLinks.firstOrNull { link ->
                                        (link.start until link.end).any { at ->
                                            layout.getBoundingBox(at).contains(point)
                                        }
                                    }
                                    if (hit != null) {
                                        latestDismissTag(hit.item)
                                    }
                                }
                            }
                            .semantics {
                                customActions = tagLinks.map { link ->
                                    val label = insertionLabels[link.item] ?: link.item
                                    CustomAccessibilityAction("取消添加标签：#$label") {
                                        latestDismissTag(link.item)
                                        true
                                    }
                                }
                            },
                        color = c.ink,
                        style = bodyStyle,
                        inlineContent = if (overflowTags.isEmpty()) tagContent else tagContent.filterKeys { it !in overflowTags },
                        onTextLayout = { layout ->
                            textLayout = layout
                            tagLinks.forEach { link ->
                                if (link.item !in overflowTags && layout.getBoundingBox(link.start).right > layout.size.width) {
                                    overflowTags.add(link.item)
                                }
                            }
                        },
                    )
                }
            }
        }

        is AiPolishState.Error -> MmDialog(
            title = "AI 优化排版",
            onDismiss = onDismiss,
            confirmLabel = "重试",
            onConfirm = onRetry,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(MmCorner.widget)
                    .background(c.diffRemovedFill)
                    .padding(12.dp)
                    .testTag("aiPolishError"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    state.message,
                    color = c.danger,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "原稿内容未受影响，仍可继续编辑或保存。",
                    color = c.secondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun AiAddedTagChip(label: String, style: TextStyle) {
    val c = LocalMemaoColors.current
    val density = LocalDensity.current
    val horizontalPadding = with(density) { AiTagHorizontalPadding.toDp() }
    val gap = with(density) { AiTagContentGap.toDp() }
    val closeSize = with(density) { AiTagCloseIconSize.toDp() }
    Row(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .clip(MmCorner.circle)
            .background(c.diffAddedFill, MmCorner.circle)
            .border(1.dp, c.positive.copy(alpha = 0.30f), MmCorner.circle)
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.positive, style = style, maxLines = 1)
        LineIcon(MmIcon.CLOSE, Modifier.size(closeSize), tint = c.positive.copy(alpha = 0.75f))
    }
}

internal fun buildDiffAnnotatedString(
    chunks: List<DiffChunk>,
    activeInsertions: List<TagInsertion>,
    c: MemaoColors,
): AnnotatedString = buildAnnotatedString {
    val deleteStyle = SpanStyle(
        color = c.danger,
        background = c.diffRemovedFill,
        textDecoration = TextDecoration.LineThrough,
    )
    val insertStyle = SpanStyle(
        color = c.positive,
        background = c.diffAddedFill,
        fontWeight = FontWeight.Medium,
    )
    val tagFallbackStyle = SpanStyle(
        color = c.positive,
        background = c.diffAddedFill,
        fontWeight = FontWeight.Medium,
    )
    val sortedInsertions = activeInsertions.sortedBy { it.range.first }
    val emittedIds = mutableSetOf<String>()
    var bodyPos = 0

    for (chunk in chunks) {
        when (chunk.op) {
            DiffOp.DELETE -> appendMarkedText(chunk.text, deleteStyle, breakLine = false)
            DiffOp.EQUAL, DiffOp.INSERT -> {
                val chunkStart = bodyPos
                val chunkEnd = bodyPos + chunk.text.length
                var cursor = chunkStart
                while (cursor < chunkEnd) {
                    val covering = sortedInsertions.firstOrNull { cursor in it.range }
                    if (covering != null) {
                        if (emittedIds.add(covering.id)) {
                            if (covering.addLeadingSpace) append(' ')
                            pushStringAnnotation(AI_TAG_ANNOTATION, covering.id)
                            pushStyle(tagFallbackStyle)
                            appendInlineContent(covering.id, "#${covering.tag}")
                            pop()
                            pop()
                            if (covering.addTrailingSpace) append(' ')
                        }
                        cursor = minOf(chunkEnd, covering.range.last + 1)
                    } else {
                        val nextTagStart = sortedInsertions
                            .firstOrNull { it.range.first > cursor && it.range.first < chunkEnd }
                            ?.range?.first ?: chunkEnd
                        val slice = chunk.text.substring(cursor - chunkStart, nextTagStart - chunkStart)
                        if (chunk.op == DiffOp.EQUAL) {
                            append(slice)
                        } else {
                            appendMarkedText(slice, insertStyle, breakLine = true)
                        }
                        cursor = nextTagStart
                    }
                }
                bodyPos = chunkEnd
            }
        }
    }
}

private fun AnnotatedString.Builder.appendMarkedText(text: String, style: SpanStyle, breakLine: Boolean) {
    var start = 0
    for (i in text.indices) {
        if (text[i] == '\n') {
            if (i > start) {
                withStyle(style) { append(text.substring(start, i)) }
            }
            withStyle(style) { append("↵") }
            if (breakLine) append('\n')
            start = i + 1
        }
    }
    if (start < text.length) {
        withStyle(style) { append(text.substring(start)) }
    }
}
