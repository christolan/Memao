package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner

@Composable
internal fun NoteTagFilter(state: MemoListState, onTag: (String?) -> Unit, onUntagged: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = if (state.untagged) "无标签" else state.tag?.let { "#$it" }
    val colors = LocalMemaoColors.current
    Row(
        Modifier.heightIn(min = TabBarControlHeight).memaoFloatingGlass(MmCorner.circle, GlassFade.Bottom),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.weight(1f, fill = false).heightIn(min = TabBarControlHeight).widthIn(min = 52.dp).testTag("openTagFilter")
                .clickable(role = Role.Button, onClickLabel = "选择标签") { open = true }
                .padding(start = 12.dp, end = if (label == null) 12.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label ?: "标签", color = colors.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (label != null) {
            MmIconButton(
                MmIcon.CLOSE, "清除标签筛选",
                modifier = Modifier.size(TabBarControlHeight).testTag("clearTagFilter"),
            ) { onTag(null) }
        }
    }
    if (open) {
        NoteTagSheet(
            state,
            onDismiss = { open = false },
            onTag = { open = false; onTag(it) },
            onUntagged = { open = false; onUntagged() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteTagSheet(state: MemoListState, onDismiss: () -> Unit, onTag: (String?) -> Unit, onUntagged: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val colors = LocalMemaoColors.current
    val term = query.trim()
    val all = "全部笔记"
    val untagged = "无标签"
    val showAll = all.contains(term, ignoreCase = true)
    val showUntagged = untagged.contains(term, ignoreCase = true)
    val tags = state.tags.filter { "#${it.tag}".contains(term, ignoreCase = true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("tagFilterSheet"),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 480.dp,
        shape = MmCorner.panelTop,
        containerColor = colors.background,
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("标签", color = colors.ink, style = MaterialTheme.typography.titleMedium)
                MmIconButton(MmIcon.CLOSE, "关闭标签面板", onClick = onDismiss)
            }
            MmField(query, { query = it }, label = "", placeholder = "查找标签", inputTag = "tagFilterSearch")
            Spacer(Modifier.height(8.dp))
            if (!showAll && !showUntagged && tags.isEmpty()) {
                Text("找不到匹配的标签", Modifier.padding(12.dp), color = colors.secondary)
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp).testTag("tagFilterOptions"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (showAll) item {
                        NoteTagOption(all, state.noteCount, state.tag == null && !state.untagged, "tag:all") { onTag(null) }
                    }
                    if (showUntagged) item {
                        NoteTagOption(untagged, state.untaggedCount, state.untagged, "filter:untagged", onUntagged)
                    }
                    items(tags, key = { it.tag }) { tag ->
                        NoteTagOption("#${tag.tag}", tag.count, state.tag == tag.tag, "tag:${tag.tag}") { onTag(tag.tag) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteTagOption(label: String, count: Int, selected: Boolean, testTag: String, onClick: () -> Unit) {
    val colors = LocalMemaoColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MmCorner.control)
            .background(if (selected) colors.action.selected else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(16.dp)) {
            if (selected) LineIcon(MmIcon.CHECK, Modifier.size(16.dp), colors.action.selectedContent)
        }
        Text(label, Modifier.weight(1f), color = if (selected) colors.action.selectedContent else colors.ink)
        Text(count.toString(), color = if (selected) colors.action.selectedContent.copy(alpha = .7f) else colors.secondary, style = MaterialTheme.typography.bodySmall)
    }
}
