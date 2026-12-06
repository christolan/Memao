package com.xiaojiwei.memao.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.media.AudioState
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors

@Composable
fun SearchPage(
    vm: MemaoViewModel,
    page: SearchViewModel,
    audio: AudioState,
    onGallery: (List<MediaDisplay>, Int) -> Unit,
    compact: Boolean,
) {
    val colors = LocalMemaoColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val state = page.state
    val scopeLabel = if (state.untagged) "无标签" else state.tag?.let { "#$it" }

    fun submit(keyword: String) {
        if (keyword.isBlank()) return
        keyboard?.hide()
        focusManager.clearFocus()
        vm.submitSearch(keyword)
    }

    fun clearScope() {
        keyboard?.hide()
        focusManager.clearFocus()
        vm.clearSearchScope()
    }

    LaunchedEffect(page) {
        if (page.input.isBlank()) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    Column(Modifier.fillMaxSize().imePadding().testTag("searchPage")) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MmGlassIcon(MmIcon.BACK, "取消", Modifier.testTag("cancelSearch")) {
                keyboard?.hide()
                focusManager.clearFocus()
                vm.closeSearch()
            }
            Row(
                Modifier.weight(1f).height(52.dp).memaoGlass(RoundedCornerShape(26.dp)).padding(start = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MmIconButton(MmIcon.SEARCH, "执行搜索", enabled = page.input.isNotBlank()) { submit(page.input) }
                BasicTextField(
                    value = page.input,
                    onValueChange = vm::searchInputChanged,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester).testTag("search")
                        .semantics { contentDescription = "搜索关键词" },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit(page.input) }),
                    cursorBrush = SolidColor(colors.ink),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (page.input.isEmpty()) Text("搜索笔记", color = colors.secondary, fontSize = 16.sp)
                            inner()
                        }
                    },
                )
                if (page.input.isNotEmpty()) {
                    MmIconButton(MmIcon.CLOSE, "清除关键词") {
                        vm.searchInputChanged("")
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "搜索范围",
                color = colors.secondary,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.width(8.dp))
            if (scopeLabel != null) {
                MmFilterChip(
                    scopeLabel, ::clearScope, Modifier.weight(1f, fill = false).testTag("clearSearchScope"),
                    clearDescription = "清除筛选，搜索全部笔记",
                )
            } else {
                Text("全部笔记", color = colors.secondary, style = MaterialTheme.typography.labelSmall)
            }
        }
        MmRule()
        when {
            page.input.isBlank() -> RecentSearches(page.recent, ::submit)
            state.keyword == page.input -> SearchResults(vm, page, audio, onGallery, compact, ::clearScope)
        }
    }
}

@Composable
private fun RecentSearches(recent: List<String>, onSearch: (String) -> Unit) {
    val colors = LocalMemaoColors.current
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("最近搜索", color = colors.secondary, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        if (recent.isEmpty()) {
            Text("暂无搜索记录", color = colors.secondary, style = MaterialTheme.typography.bodySmall)
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { keyword ->
                    Box(
                        Modifier.heightIn(min = 36.dp).memaoGlass(RoundedCornerShape(18.dp))
                            .clickable(role = Role.Button) { onSearch(keyword) }.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(keyword, color = colors.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResults(
    vm: MemaoViewModel,
    page: SearchViewModel,
    audio: AudioState,
    onGallery: (List<MediaDisplay>, Int) -> Unit,
    compact: Boolean,
    onClearScope: () -> Unit,
) {
    val colors = LocalMemaoColors.current
    val state = page.state
    val shared = vm.state
    val offline = state.offline || shared.offline
    val error = state.error ?: shared.error
    val refreshState = rememberPullToRefreshState()
    Box(Modifier.fillMaxSize().clipToBounds().pullToRefresh(
        state = refreshState,
        isRefreshing = state.refreshing,
        enabled = !state.loading,
        onRefresh = page::pullRefresh,
    )) {
        LazyColumn(
            Modifier.fillMaxSize().testTag("searchResults").semantics {
                if (!state.loading) customActions = listOf(CustomAccessibilityAction("刷新搜索结果") {
                    page.pullRefresh()
                    true
                })
            },
            state = page.listState,
            contentPadding = MemoListContentPadding,
            verticalArrangement = Arrangement.spacedBy(MemoCardSpacing),
        ) {
            if (offline) {
                item(key = "offline") {
                    Text("当前只搜索已缓存的内容，联网后可以查找更多。", color = colors.secondary, style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let {
                item(key = "error") {
                    StateBanner(it, error = true, action = {
                        MmButton("重试", { vm.dismissError(); page.refresh() })
                    })
                }
            }
            if (state.memos.isEmpty() && error == null) {
                if (!state.refreshing && (state.loading || !state.cacheReady)) {
                    items(3) { SkeletonRow() }
                } else {
                    item(key = "empty") {
                        val filtered = state.tag != null || state.untagged
                        EmptyFeed(
                            "没有匹配的笔记",
                            when {
                                state.untagged -> "当前只搜索未加标签的笔记。"
                                state.tag != null -> "当前只搜索 #${state.tag}。"
                                else -> "试试其他关键词。"
                            },
                            MmIcon.SEARCH,
                            action = if (filtered) ({
                                MmButton(
                                    "搜索全部笔记", onClearScope,
                                    Modifier.border(1.dp, colors.divider, RoundedCornerShape(8.dp)).testTag("searchAllNotes"),
                                    enabled = !state.loading,
                                )
                            }) else null,
                        )
                    }
                }
            }
            items(state.memos, key = { it.name }) { memo ->
                MemoRow(
                    memo = memo,
                    selected = shared.editor?.memoName == memo.name,
                    audio = audio,
                    vm = vm,
                    onGallery = onGallery,
                    compact = compact,
                    expanded = page.expandedMemos[memo.name] == true,
                    onToggle = {
                        if (page.expandedMemos[memo.name] == true) page.expandedMemos.remove(memo.name)
                        else page.expandedMemos[memo.name] = true
                    },
                )
            }
            if (state.hasMore && !offline) {
                item(key = "more") {
                    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                        MmButton(if (state.loading && !state.refreshing) "正在加载…" else "加载更多", page::loadMore, enabled = !state.loading)
                    }
                }
            }
        }
        PullToRefreshDefaults.Indicator(
            state = refreshState,
            isRefreshing = state.refreshing,
            modifier = Modifier.align(Alignment.TopCenter),
            containerColor = colors.background,
            color = colors.ink,
        )
    }
}
