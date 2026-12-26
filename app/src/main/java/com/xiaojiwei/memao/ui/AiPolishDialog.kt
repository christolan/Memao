package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.ai.DiffChunk
import com.xiaojiwei.memao.ai.DiffOp
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner

sealed interface AiPolishState {
    data object Unconfigured : AiPolishState
    data object Loading : AiPolishState
    data object NoChange : AiPolishState
    data class Preview(val original: String, val polished: String, val chunks: List<DiffChunk>) : AiPolishState
    data class Error(val message: String) : AiPolishState
}

@Composable
internal fun AiPolishDialog(
    state: AiPolishState,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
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
            message = "当前排版已很整齐，没有发现需要调整的格式或错别字。",
            onDismiss = onDismiss,
            onCancel = onRetry,
            cancelLabel = "重新生成",
            confirmLabel = "知道了",
            onConfirm = onDismiss,
        )

        is AiPolishState.Preview -> {
            val annotated = remember(state.chunks, c) { buildDiffAnnotatedString(state.chunks, c) }
            MmDialog(
                title = "AI 优化排版",
                onDismiss = onDismiss,
                confirmLabel = "应用",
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
                        color = c.ink,
                        fontSize = 14.sp,
                        lineHeight = 24.sp,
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

internal fun buildDiffAnnotatedString(chunks: List<DiffChunk>, c: MemaoColors): AnnotatedString = buildAnnotatedString {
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
    for (chunk in chunks) {
        when (chunk.op) {
            DiffOp.EQUAL -> append(chunk.text)
            DiffOp.DELETE -> appendMarkedText(chunk.text, deleteStyle, breakLine = false)
            DiffOp.INSERT -> appendMarkedText(chunk.text, insertStyle, breakLine = true)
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
