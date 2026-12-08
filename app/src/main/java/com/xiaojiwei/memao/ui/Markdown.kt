package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.*
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser
import java.net.URI
import kotlin.math.roundToInt

private val markdownParser = Parser.builder()
    .extensions(listOf(TaskListItemsExtension.create()))
    .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
    .build()

private val MemoExpandGap = 12.dp
private val MemoExpandFade = 42.dp
private const val MemoFoldLines = 6

private fun Modifier.fadeLastLine(coveredWidth: Int, textLayout: () -> TextLayoutResult?): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val layout = textLayout() ?: return@drawWithContent
        val lastLine = layout.lineCount - 1
        val top = layout.getLineTop(lastLine)
        val height = layout.getLineBottom(lastLine) - top
        val fadeEnd = size.width - coveredWidth - MemoExpandGap.toPx()
        val fadeStart = fadeEnd - MemoExpandFade.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                1f to Color.Black,
                startX = fadeStart,
                endX = fadeEnd,
            ),
            topLeft = Offset(fadeStart.coerceAtLeast(0f), top),
            size = Size(size.width - fadeStart.coerceAtLeast(0f), height),
            blendMode = BlendMode.DstOut,
        )
    }

/** CommonMark is only parsed to native text. HTML is shown literally and is never executed. */
@Composable
fun Markdown(content: String, modifier: Modifier = Modifier, compact: Boolean = false) {
    val root = remember(content) { markdownParser.parse(content) }
    val lines = remember(content) { content.lines() }
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(if(compact) 6.dp else 12.dp)) {
            var child = root.firstChild
            while(child != null) {
                MarkdownBlock(child, lines, compact)
                child = child.next
            }
        }
    }
}

private data class MemoIndent(
    val marker: String = "",
    val checked: Boolean? = null,
    val quote: Boolean = false,
    val visible: Boolean = true,
)

private data class MemoTextBlock(
    val text: AnnotatedString,
    val indents: List<MemoIndent>,
    val gap: Int,
    val heading: Boolean = false,
    val secondary: Boolean = false,
    val rule: Boolean = false,
)

/** Keep block decorations while exposing each text layout to one shared visual-line budget. */
private fun memoTextBlocks(root: Node, lines: List<String>, color: Color, compact: Boolean, tags: List<String>): List<MemoTextBlock> {
    val result=mutableListOf<MemoTextBlock>()
    fun visit(node: Node, indents: List<MemoIndent>, gap: Int) {
        fun add(text: AnnotatedString, heading: Boolean=false, secondary: Boolean=false, rule: Boolean=false) {
            result+=MemoTextBlock(text,indents,gap,heading,secondary,rule)
        }
        fun children(parent: Node, nested: List<MemoIndent>, spacing: Int) {
            var child=parent.firstChild
            var first=true
            while(child!=null) {
                if(child !is TaskListItemMarker) {
                    visit(child,nested,if(first)gap else spacing)
                    first=false
                }
                child=child.next
            }
        }
        when(node) {
            is Heading -> {
                val raw=source(node,lines)
                if(raw.lines().drop(1).any {it.trim().matches(Regex("=+|-+"))})add(AnnotatedString(raw))
                else add(inlineText(node,color,nativeLinks=false,tags=tags),heading=true)
            }
            is Paragraph -> add(inlineText(node,color,nativeLinks=false,tags=tags))
            is BlockQuote -> children(node,indents+MemoIndent(quote=true),8)
            is BulletList, is OrderedList -> {
                var item=node.firstChild
                var index=(node as? OrderedList)?.markerStartNumber ?: 1
                var first=true
                while(item!=null) {
                    val task=item.firstChild as? TaskListItemMarker
                    val marker=MemoIndent(marker=if(node is OrderedList)"${index++}." else "•",checked=task?.isChecked)
                    val start=result.size
                    visit(item,indents+marker,if(first)gap else 4)
                    // A wrapped/nested item's subsequent blocks retain the indent, not a second bullet.
                    for(i in start+1 until result.size) {
                        val block=result[i]
                        result[i]=block.copy(indents=block.indents.mapIndexed {j,indent->if(j==indents.size)indent.copy(visible=false)else indent})
                    }
                    first=false
                    item=item.next
                }
            }
            is TaskListItemMarker -> Unit
            is ThematicBreak -> add(AnnotatedString(""),rule=true)
            is FencedCodeBlock -> add(AnnotatedString(source(node,lines).ifBlank {node.literal}),secondary=true)
            is IndentedCodeBlock -> add(AnnotatedString(source(node,lines).ifBlank {node.literal}),secondary=true)
            is HtmlBlock -> add(AnnotatedString(node.literal.trimEnd()),secondary=true)
            else -> if(node.firstChild!=null)children(node,indents,if(node is Document)if(compact)6 else 12 else 4)
                else source(node,lines).takeIf {it.isNotBlank()}?.let {add(AnnotatedString(it))}
        }
    }
    visit(root,emptyList(),0)
    return result
}

@Composable
internal fun memoBodyTextStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(
    fontSize = 16.sp,
    lineHeight = 26.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private data class MemoTagBounds(val tag: String, val bounds: Rect)

/** Drawing and hit testing share the whole visible capsule, including its padded sides. */
private fun visibleTagBounds(
    layout: TextLayoutResult,
    tags: List<AnnotatedString.Range<String>>,
    inset: Float,
    strokeWidth: Float,
): List<MemoTagBounds> = buildList {
    tags.forEach { tag ->
        for (line in 0 until layout.lineCount) {
            val start = maxOf(tag.start, layout.getLineStart(line))
            // visibleEnd excludes elided characters, so hidden tags cannot intercept taps.
            val end = minOf(tag.end, layout.getLineEnd(line, visibleEnd = true))
            if (start < end) {
                val boxes = (start until end).map { layout.getBoundingBox(it) }
                val left = boxes.minOf { it.left }.coerceAtLeast(0f)
                val right = boxes.maxOf { it.right }.coerceAtMost(layout.size.width.toFloat())
                val top = layout.getLineTop(line) + inset
                val height = (layout.getLineBottom(line) - layout.getLineTop(line) - inset * 2).coerceAtLeast(1f)
                if (right > left) {
                    val x = left + strokeWidth / 2
                    val width = (right - left - strokeWidth).coerceAtLeast(1f)
                    add(MemoTagBounds(tag.item, Rect(x, top, x + width, top + height)))
                }
            }
        }
    }
}

/** Six rendered lines across all Markdown blocks, including wraps caused by width or font scale. */
@Composable
fun FoldableMarkdown(
    content: String,
    expanded: Boolean,
    onOverflowChange: (Boolean)->Unit,
    onClick: ()->Unit,
    onLongClick: ()->Unit,
    modifier: Modifier=Modifier,
    compact: Boolean=false,
    tags: List<String> = emptyList(),
    onTagClick: (String)->Unit = {},
) {
    val c=LocalMemaoColors.current
    val density=LocalDensity.current
    val measurer=rememberTextMeasurer()
    val uriHandler=LocalUriHandler.current
    val haptics=LocalHapticFeedback.current
    val latestClick by rememberUpdatedState(onClick)
    val latestLongClick by rememberUpdatedState(onLongClick)
    val latestTagClick by rememberUpdatedState(onTagClick)
    val body=memoBodyTextStyle()
    val heading=body.copy(fontSize=17.sp,fontWeight=FontWeight.Medium)
    val blocks=remember(content,c.ink,compact,tags) {memoTextBlocks(markdownParser.parse(content),content.lines(),c.ink,compact,tags)}
    val iconSize=with(density) {body.fontSize.toDp()}.coerceAtLeast(MmIconSize.Toolbar)
    val markerLineHeight=with(density) {body.lineHeight.toDp()}.coerceAtLeast(iconSize)
    fun indentWidth(indent:MemoIndent)=when {
        indent.quote -> 16.dp
        indent.checked!=null -> iconSize+8.dp
        else -> with(density) {measurer.measure(AnnotatedString(indent.marker+"  "),body).size.width.toDp()}
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widths=blocks.map {block->block.indents.map(::indentWidth)}
        val bodyWidth = with(density) { maxWidth.roundToPx() }
        val indents = with(density) { widths.map { row -> row.sumOf { it.roundToPx() } } }
        val layouts=blocks.mapIndexed {index,block->
            if(block.rule)null else measurer.measure(block.text,if(block.heading)heading else body,
                constraints=Constraints(maxWidth=(bodyWidth - indents[index]).coerceAtLeast(1)))
        }
        val overflowing=layouts.sumOf {it?.lineCount?:0}>MemoFoldLines
        val foldedRight = if (overflowing && !expanded) {
            var remaining = MemoFoldLines
            var right = 0f
            layouts.forEachIndexed { index, layout ->
                if (layout != null && remaining > 0) {
                    val visible = minOf(remaining, layout.lineCount)
                    repeat(visible) { line -> right = maxOf(right, indents[index] + layout.getLineRight(line)) }
                    remaining -= visible
                }
            }
            right.roundToInt()
        } else null
        SideEffect {onOverflowChange(overflowing)}
        Column {
            var remaining=if(expanded)Int.MAX_VALUE else MemoFoldLines
            blocks.forEachIndexed {index,block->
                if(remaining>0) {
                    val lineCount=layouts[index]?.lineCount?:0
                    val visibleLines=minOf(remaining,lineCount)
                    if(index>0)Spacer(Modifier.height(block.gap.dp))
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        block.indents.forEachIndexed {indentIndex,indent->
                            val width=widths[index][indentIndex]
                            when {
                                indent.quote -> Box(Modifier.width(width).fillMaxHeight()) {Box(Modifier.width(2.dp).fillMaxHeight().background(c.divider))}
                                !indent.visible -> Spacer(Modifier.width(width))
                                indent.checked!=null -> Box(Modifier.width(width).height(markerLineHeight).semantics {contentDescription=if(indent.checked)"已完成待办" else "未完成待办"},contentAlignment=Alignment.CenterStart) {
                                    LineIcon(if(indent.checked)MmIcon.CHECKED else MmIcon.UNCHECKED,Modifier.size(iconSize),c.secondary)
                                }
                                else -> Text(indent.marker,Modifier.width(width),color=c.secondary,style=body)
                            }
                        }
                        if(block.rule)Box(Modifier.weight(1f)){MmRule()}
                        else {
                            var textLayout by remember(block.text) {mutableStateOf<TextLayoutResult?>(null)}
                            val links=block.text.getStringAnnotations("url",0,block.text.length)
                            val tagLinks=block.text.getStringAnnotations("tag",0,block.text.length)
                            val style = if (block.heading) heading else body
                            val showExpand = foldedRight != null && visibleLines == remaining
                            val expandLabel = "展开"
                            val expandLayout = if (showExpand) measurer.measure(AnnotatedString(expandLabel), style) else null
                            val expandWidth = expandLayout?.size?.width
                            val endInset = if (expandWidth != null && foldedRight != null) {
                                (bodyWidth - foldedRight).coerceIn(0, (bodyWidth - indents[index] - expandWidth).coerceAtLeast(0))
                            } else 0
                            val coveredWidth = expandWidth?.plus(endInset)
                            val fade = coveredWidth?.let { Modifier.fadeLastLine(it) { textLayout } } ?: Modifier
                            val fadeTag = if (showExpand) Modifier.testTag("memoFoldFade") else Modifier
                            Box(Modifier.weight(1f).then(fadeTag)) {
                                Text(block.text,Modifier.fillMaxWidth().testTag("memoLineText").then(fade).drawBehind {
                                    val layout=textLayout ?: return@drawBehind
                                    // Paint inside the existing line box: decoration never changes line metrics.
                                    visibleTagBounds(layout,tagLinks,2.dp.toPx(),1.dp.toPx()).forEach {tag->
                                        val bounds=tag.bounds
                                        drawRoundRect(c.secondary.copy(alpha=0.6f),bounds.topLeft,bounds.size,
                                            CornerRadius(bounds.height/2),style=Stroke(1.dp.toPx()))
                                    }
                                }.pointerInput(block.text,links,tagLinks,coveredWidth) {
                                    detectTapGestures(
                                        onTap={point->
                                            val layout=textLayout
                                            if (coveredWidth != null && layout != null &&
                                                point.y >= layout.getLineTop(layout.lineCount - 1) &&
                                                point.x >= size.width - coveredWidth - MemoExpandGap.toPx() - MemoExpandFade.toPx()
                                            ) {
                                                latestClick()
                                                return@detectTapGestures
                                            }
                                            val tag=layout?.let {
                                                visibleTagBounds(it,tagLinks,with(density){2.dp.toPx()},with(density){1.dp.toPx()})
                                                    .firstOrNull {capsule->capsule.bounds.contains(point)}
                                            }
                                            if(tag!=null) {
                                                latestTagClick(tag.tag)
                                                return@detectTapGestures
                                            }
                                            val offset=layout?.getOffsetForPosition(point)
                                            val hit=offset?.takeIf {at->
                                                layout!=null&&at<block.text.length&&
                                                    at<layout.getLineEnd(layout.getLineForVerticalPosition(point.y),visibleEnd=true)&&
                                                    layout.getBoundingBox(at).contains(point)
                                            }
                                            val link=hit?.let {at->links.firstOrNull {at>=it.start&&at<it.end}}
                                            when {
                                                link!=null -> runCatching {uriHandler.openUri(link.item)}
                                                else -> latestClick()
                                            }
                                        },
                                        onLongPress={haptics.performHapticFeedback(HapticFeedbackType.LongPress);latestLongClick()},
                                    )
                                }.semantics {
                                    customActions=links.map {link->CustomAccessibilityAction("打开链接："+block.text.text.substring(link.start,link.end)) {runCatching {uriHandler.openUri(link.item)}.isSuccess}}+
                                        tagLinks.map {tag->CustomAccessibilityAction("筛选标签：#"+tag.item) {latestTagClick(tag.item);true}}
                                },color=if(block.secondary)c.secondary else c.ink,style=style,
                                    maxLines=visibleLines.coerceAtLeast(1),overflow=if(showExpand)TextOverflow.Clip else TextOverflow.Ellipsis,onTextLayout={textLayout=it})
                                if (expandLayout != null) {
                                    Text(
                                        expandLabel,
                                        modifier = Modifier.align(AbsoluteAlignment.TopRight).absoluteOffset {
                                            val baseline = textLayout?.lastBaseline ?: expandLayout.firstBaseline
                                            IntOffset(-endInset, (baseline - expandLayout.firstBaseline).roundToInt())
                                        }.clickable(role = Role.Button) { latestClick() },
                                        color = c.action.inlineContent,
                                        style = style,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                    remaining-=visibleLines
                }
            }
        }
    }
}

private fun source(node: Node, lines: List<String>): String = node.sourceSpans.joinToString("\n") { span ->
    lines.getOrNull(span.lineIndex)?.let { line ->
        val start = span.columnIndex.coerceIn(0,line.length)
        line.substring(start,(start+span.length).coerceAtMost(line.length))
    }.orEmpty()
}

@Composable
private fun MarkdownBlock(node: Node, lines: List<String>, compact: Boolean) {
    val c = LocalMemaoColors.current
    val body = if(compact) MaterialTheme.typography.bodyMedium.copy(fontSize=14.sp,lineHeight=26.sp)
        else MaterialTheme.typography.bodyLarge
    when(node) {
        is Heading -> {
            val raw = source(node, lines)
            // Memos 0.31 disables Setext headings; preserve them as ordinary text here too.
            if(raw.lines().drop(1).any { it.trim().matches(Regex("=+|-+")) }) {
                Text(raw,color=c.ink,style=body)
            } else Text(inlineText(node,c.ink),color=c.ink,style=body.copy(
                fontSize=(if(compact) 18 else 24).sp,
                lineHeight=(if(compact) 28 else 34).sp,
                fontWeight=FontWeight.Medium,
            ))
        }
        is Paragraph -> Text(inlineText(node,c.ink),color=c.ink,style=body)
        is BlockQuote -> Row {
            Box(Modifier.width(2.dp).heightIn(min=28.dp).background(c.divider))
            Column(Modifier.padding(start=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Children(node,lines,compact) }
        }
        is BulletList, is OrderedList -> {
            var item=node.firstChild
            var index=(node as? OrderedList)?.markerStartNumber ?: 1
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                while(item!=null) {
                    val current=item
                    // CommonMark prepends the marker to ListItem, before its Paragraph.
                    val task=current.firstChild as? TaskListItemMarker
                    Row {
                        if(task!=null) {
                            val density=LocalDensity.current
                            val iconSize=with(density) {body.fontSize.toDp()}.coerceAtLeast(MmIconSize.Toolbar)
                            val lineHeight=with(density) {body.lineHeight.toDp()}.coerceAtLeast(iconSize)
                            Box(Modifier.width(iconSize+8.dp).height(lineHeight).semantics {
                                contentDescription=if(task.isChecked)"已完成待办" else "未完成待办"
                            },contentAlignment=Alignment.CenterStart) {
                                LineIcon(if(task.isChecked)MmIcon.CHECKED else MmIcon.UNCHECKED,Modifier.size(iconSize),c.secondary)
                            }
                        } else Text(if(node is OrderedList) "${index++}.  " else "•  ",color=c.secondary,style=body)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) { Children(current,lines,compact) }
                    }
                    item=current.next
                }
            }
        }
        is TaskListItemMarker -> Unit // The list row renders its read-only icon.
        is ThematicBreak -> MmRule()
        is FencedCodeBlock -> Text(source(node,lines).ifBlank { node.literal },color=c.secondary,style=body)
        is IndentedCodeBlock -> Text(source(node,lines).ifBlank { node.literal },color=c.secondary,style=body)
        is HtmlBlock -> Text(node.literal.trimEnd(),color=c.secondary,style=body)
        else -> {
            if(node.firstChild!=null) Column { Children(node,lines,compact) }
            else source(node,lines).takeIf { it.isNotBlank() }?.let { Text(it,color=c.ink,style=body) }
        }
    }
}

@Composable
private fun Children(node: Node, lines: List<String>, compact: Boolean) {
    var child=node.firstChild
    while(child!=null) { MarkdownBlock(child,lines,compact);child=child.next }
}

private fun inlineText(node: Node, color: Color, nativeLinks: Boolean = true, tags: List<String> = emptyList()): AnnotatedString {
    val builder=AnnotatedString.Builder()
    val knownTags=tags.filter {it.isNotBlank()}.distinct().sortedByDescending {it.length}
    // Only plain text may contain tags. Link labels, code and HTML stay literal.
    fun appendText(value: String, allowTags: Boolean) {
        if(!allowTags || knownTags.isEmpty()) {builder.append(value);return}
        val pattern=Regex("(?<![\\p{L}\\p{N}_/#])#("+knownTags.joinToString("|") {Regex.escape(it)}+")(?=$|[^\\p{L}\\p{N}_/-])")
        var cursor=0
        pattern.findAll(value).forEach {match->
            builder.append(value.substring(cursor,match.range.first))
            builder.pushStringAnnotation("tag",match.groupValues[1])
            builder.pushStyle(SpanStyle(fontSize=0.9.em))
            // Match the title capsule's roomy sides while scaling with text, without changing line height.
            builder.append("\u00a0\u00a0\u00a0"+match.value+"\u00a0\u00a0\u00a0")
            builder.pop();builder.pop()
            cursor=match.range.last+1
        }
        builder.append(value.substring(cursor))
    }
    fun visitChildren(parent: Node, allowTags: Boolean = true) {
        var child=parent.firstChild
        while(child!=null) {
            val n=child
            when(n) {
                is org.commonmark.node.Text -> appendText(n.literal,allowTags)
                is SoftLineBreak, is HardLineBreak -> builder.append("\n")
                is StrongEmphasis -> {builder.pushStyle(SpanStyle(fontWeight=FontWeight.Bold));visitChildren(n,allowTags);builder.pop()}
                is Emphasis -> {builder.pushStyle(SpanStyle(fontStyle=FontStyle.Italic));visitChildren(n,allowTags);builder.pop()}
                is Link -> {
                    val scheme=runCatching { URI(n.destination).scheme?.lowercase() }.getOrNull()
                    if(scheme in setOf("http","https","mailto")) {
                        if(nativeLinks)builder.pushLink(LinkAnnotation.Url(n.destination,TextLinkStyles(style=SpanStyle(color=color,textDecoration=TextDecoration.Underline))))
                        else {
                            builder.pushStringAnnotation("url",n.destination)
                            builder.pushStyle(SpanStyle(color=color,textDecoration=TextDecoration.Underline))
                        }
                        visitChildren(n,false);builder.pop()
                        if(!nativeLinks)builder.pop()
                    } else visitChildren(n,false)
                }
                is Image -> {builder.append("[图片：");visitChildren(n,false);builder.append("]")}
                is Code -> builder.append("`"+n.literal+"`")
                is HtmlInline -> builder.append(n.literal)
                is TaskListItemMarker -> Unit
                else -> visitChildren(n,allowTags)
            }
            child=n.next
        }
    }
    visitChildren(node)
    return builder.toAnnotatedString()
}
