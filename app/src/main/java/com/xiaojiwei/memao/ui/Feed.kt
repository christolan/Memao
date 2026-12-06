package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.media.AudioState
import com.xiaojiwei.memao.model.Draft
import com.xiaojiwei.memao.model.Memo
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.distinctUntilChanged

fun displayTime(raw:String):String=runCatching {DateTimeFormatter.ofPattern("yyyy.MM.dd  HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(raw))}.getOrDefault(raw.take(16).replace('T',' '))
fun displayTime(raw:Long):String=displayTime(Instant.ofEpochMilli(raw).toString())
fun visibilityLabel(value:String):String=when(value){"PUBLIC"->"公开";"PROTECTED"->"受保护";else->"私密"}
fun visibilityIcon(value:String):MmIcon=when(value){"PUBLIC"->MmIcon.PUBLIC;"PROTECTED"->MmIcon.PROTECTED;else->MmIcon.LOCK}
internal val MemoCardSpacing = 12.dp
internal val MemoListContentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 16.dp)
private val MemoCardShape = RoundedCornerShape(28.dp)
private val MemoCardPadding = PaddingValues(12.dp)

@Composable
fun NotesPage(vm:MemaoViewModel,page:NotesViewModel,audio:AudioState,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean) {
    MemoListPage(vm,page,audio,onGallery,compact)
}

@Composable
fun ArchivePage(vm:MemaoViewModel,page:ArchiveViewModel,audio:AudioState,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean) {
    MemoListPage(vm,page,audio,onGallery,compact)
}

@Composable
private fun TrackPageScroll(page:ListPageViewModel) {
    val owner=page.accountId
    val scrollKey=page.scrollKey
    val listState=page.listState
    LaunchedEffect(page,owner,scrollKey,listState) {
        snapshotFlow {listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset}
            .distinctUntilChanged().collect {page.saveScroll(owner,scrollKey,it.first,it.second)}
    }
}

@Composable
fun DraftsPage(vm:MemaoViewModel,page:DraftsViewModel,compact:Boolean) {
    val drafts=page.state.drafts
    val shared=vm.state
    val c=LocalMemaoColors.current
    key(page.accountId) {
        TrackPageScroll(page)
        Column(Modifier.fillMaxSize().testTag("feedPage")) {
            MmTopBar("草稿")
            if(!page.state.cacheReady)Box(Modifier.weight(1f).fillMaxWidth())
            else LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(bottom=LocalBottomChrome.current).testTag("feedList"),state=page.listState,
                contentPadding=PaddingValues(start=16.dp,top=12.dp,end=16.dp,bottom=16.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                item(key="header") {
                    Column {
                        Text("草稿保存在这台设备",color=c.onField,style=MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(16.dp));MmRule()
                    }
                }
                shared.error?.let {error->item(key="error") {
                    StateBanner(error,error=true,action={MmButton("关闭提示",vm::dismissError)})
                }}
                if(drafts.isEmpty())item {EmptyFeed("还没有草稿","编辑未发送的内容会自动保存在这里。",MmIcon.DRAFT)}
                items(drafts,key={it.id}) {draft->DraftRow(draft,shared.draftDetail?.id==draft.id||shared.editor?.id==draft.id){vm.showDraft(draft)}}
            }
        }
    }
}

@Composable
private fun MemoListPage(vm:MemaoViewModel,page:MemoListViewModel,audio:AudioState,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean) {
    val s=page.state
    val shared=vm.state
    val c=LocalMemaoColors.current
    val notes=page.page==UiPage.NOTES
    key(page.accountId,page.scrollKey) {
        TrackPageScroll(page)
        s.memoToReveal?.let { name ->
            val index = s.memos.indexOfFirst { it.name == name }
            if (index >= 0) {
                val listState = page.listState
                val itemIndex = index + (if (notes) 0 else 1) + (if (shared.error == null) 0 else 1)
                LaunchedEffect(listState, name, itemIndex) {
                    listState.requestScrollToItem(itemIndex)
                    page.completeMemoReveal(name)
                }
            }
        }
        val refreshState=rememberPullToRefreshState()
        Column(Modifier.fillMaxSize().testTag("feedPage")) {
            MmTopBar(page.page.title,filterTag=if(notes)s.tag else null,filterUntagged=notes&&s.untagged,onClearTag={vm.setTag(null)},below={
                if(notes)NoteTagStrip(s,vm)
            }) {
                if(notes)MmGlassIcon(MmIcon.SEARCH,"搜索",Modifier.testTag("openSearch"),onClick=vm::openSearch)
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(bottom=LocalBottomChrome.current).clipToBounds().pullToRefresh(
                state=refreshState,isRefreshing=s.refreshing,enabled=!s.loading,onRefresh=page::pullRefresh,
            )) {
                if(!s.cacheReady)Column(
                    Modifier.fillMaxSize().padding(MemoListContentPadding),
                    verticalArrangement = Arrangement.spacedBy(MemoCardSpacing),
                ) {
                    repeat(3) {SkeletonRow()}
                }
                else LazyColumn(Modifier.fillMaxSize().testTag("feedList").semantics {
                    if(!s.loading)customActions=listOf(CustomAccessibilityAction(if(notes)"刷新笔记" else "刷新归档") {page.pullRefresh();true})
                },state=page.listState,contentPadding=MemoListContentPadding,
                    verticalArrangement = Arrangement.spacedBy(MemoCardSpacing)) {
                    if(!notes)item(key="header") {
                        Column {
                            Text("已归档的记录",color=c.onField,style=MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(16.dp))
                            MmRule()
                        }
                    }
                    shared.error?.let {error->item(key="error") {
                        Column(Modifier.padding(vertical=12.dp)) {
                            Text(error,color=c.danger,style=MaterialTheme.typography.bodySmall)
                            Row {MmButton("重试",{vm.dismissError();page.refresh()});MmButton("关闭提示",vm::dismissError)}
                            MmRule()
                        }
                    }}
                    if(s.loading&&!s.refreshing&&s.memos.isEmpty())items(3) {SkeletonRow()}
                    if((!s.loading||s.refreshing)&&s.memos.isEmpty())item {
                        val filtered=notes&&(s.tag!=null||s.untagged)
                        EmptyFeed(if(filtered)"没有找到记录" else if(!notes)"归档为空" else "写下此刻的想法",
                            if(shared.offline)"当前只显示已缓存的内容，联网后可查看更多。"
                            else if(filtered)"试试其他标签。"
                            else if(!notes)"归档后的笔记会出现在这里，可随时恢复。"
                            else "文字、图片或一段音频，都值得留住。",
                            icon=if(filtered)MmIcon.SEARCH else if(!notes)MmIcon.ARCHIVE else MmIcon.NOTES)
                    }
                    items(s.memos,key={it.name}) {memo->
                        MemoRow(memo,shared.editor?.memoName==memo.name,audio,vm,onGallery,compact,
                            expanded=page.expandedMemos[memo.name]==true,
                            onToggle={if(page.expandedMemos[memo.name]==true)page.expandedMemos.remove(memo.name)else page.expandedMemos[memo.name]=true})
                    }
                    if(s.hasMore)item {Box(Modifier.fillMaxWidth().padding(top=12.dp),contentAlignment=Alignment.Center){MmButton(if(s.loading&&!s.refreshing)"正在加载…" else "加载更多",page::loadMore,enabled=!s.loading)}}
                    else if(s.memos.isNotEmpty())item {Text(if(shared.offline)"以上为已缓存内容" else "已显示全部记录",Modifier.fillMaxWidth().padding(vertical=28.dp),color=c.onField,style=MaterialTheme.typography.labelSmall)}
                }
                PullToRefreshDefaults.Indicator(
                    state=refreshState,isRefreshing=s.refreshing,
                    modifier=Modifier.align(Alignment.TopCenter).testTag("feedRefreshIndicator"),
                    containerColor=c.background,color=c.ink,
                )
                if (notes) shared.message?.let { message ->
                    MessageNotice(message, vm::dismissMessage, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

@Composable
internal fun MemoRow(memo:Memo,selected:Boolean,audio:AudioState,vm:MemaoViewModel,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean,expanded:Boolean,onToggle:()->Unit) {
    val c=LocalMemaoColors.current
    val clipboard=LocalClipboardManager.current
    val shared=vm.state
    var overflowing by remember(memo.content) {mutableStateOf(false)}
    var menuOpen by remember {mutableStateOf(false)}
    var deleting by remember {mutableStateOf(false)}
    val toggle={if(overflowing)onToggle()}
    val edit={if(!shared.busy)vm.editMemo(memo)}
    val noteTextStyle = memoBodyTextStyle()
    val headerTextStyle = noteTextStyle.copy(fontSize = 13.sp)
    Column(
        Modifier.fillMaxWidth().testTag("memoCard:${memo.name}")
            .memaoGlass(MemoCardShape, content = true)
            .then(if (selected) Modifier.border(1.dp, c.ink, MemoCardShape) else Modifier)
            .padding(MemoCardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 26.dp).testTag("memoHeader:${memo.name}"),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    displayTime(memo.createTime),
                    modifier = Modifier.weight(1f).testTag("memoTime:${memo.name}")
                        .combinedClickable(onClick = {}, onLongClickLabel = "编辑笔记", onLongClick = edit),
                    color = c.memoMetadata,
                    style = headerTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (memo.visibility != "PRIVATE") {
                    Text(visibilityLabel(memo.visibility), color = c.memoMetadata, style = headerTextStyle, maxLines = 1)
                }
            }
            Box {
                Box(
                    modifier = Modifier.size(width = 30.dp, height = 26.dp).testTag("memoActions:${memo.name}")
                        .clickable(role = Role.Button) { menuOpen = true }
                        .semantics { contentDescription = "笔记操作" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(MmIcon.MORE, Modifier.size(15.dp), c.memoMetadata)
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false},containerColor=c.background) {
                    DropdownMenuItem(text={Text("编辑",color=c.ink)},leadingIcon={LineIcon(MmIcon.EDIT)},enabled=!shared.busy,onClick={menuOpen=false;edit()})
                    DropdownMenuItem(text={Text("复制正文",color=c.ink)},leadingIcon={LineIcon(MmIcon.COPY)},onClick={menuOpen=false;clipboard.setText(AnnotatedString(memo.content));vm.notify("已复制正文")})
                    DropdownMenuItem(text={Text(if(memo.archived)"取消归档" else "归档笔记",color=c.ink)},leadingIcon={LineIcon(if(memo.archived)MmIcon.UNARCHIVE else MmIcon.ARCHIVE)},enabled=!shared.busy,onClick={menuOpen=false;vm.archiveMemo(memo)})
                    DropdownMenuItem(text={Text("删除笔记",color=c.danger)},leadingIcon={LineIcon(MmIcon.DELETE,tint=c.danger)},enabled=!shared.busy,onClick={menuOpen=false;deleting=true})
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().testTag("memo:${memo.name}")
            .pointerInput(memo,overflowing,expanded,shared.busy) {
                detectTapGestures(onTap={toggle()},onLongPress={edit()})
            }.semantics {
                stateDescription=if(!overflowing)"全文" else if(expanded)"已展开" else "已折叠"
                if (overflowing) {
                    role = Role.Button
                    onClick(label = if (expanded) "收起正文" else "展开正文") { toggle(); true }
                }
                onLongClick(label="编辑笔记") {edit();true}
            }) {
            if(memo.content.isNotBlank())FoldableMarkdown(memo.content,expanded,{overflowing=it},toggle,edit,compact=compact,tags=memo.tags,onTagClick=vm::filterByBodyTag)
            else Text(if(memo.attachments.any {it.isImage})"图片记录" else "音频记录",color=c.secondary,style=noteTextStyle)
        }
        if(memo.attachments.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            AttachmentList(memo.attachments.map(vm::media),audio,{vm.loadMedia(it)},{vm.loadMedia(it,true)},vm.audio::seekTo,onGallery,feedLayout=true)
        }
    }
    if(deleting)MmDialog("删除这条笔记？","这条笔记、关联附件和所有评论及回复都会被删除。",onDismiss={deleting=false},
        actions={MmButton("取消",{deleting=false});MmButton("删除笔记",{deleting=false;vm.deleteMemo(memo)},danger=true)})
}

@Composable
private fun DraftRow(draft:Draft,selected:Boolean,onClick:()->Unit) {
    val c=LocalMemaoColors.current
    Column(Modifier.fillMaxWidth().testTag("draft:${draft.id}").memaoGlass(RoundedCornerShape(28.dp), content=true).then(if(selected)Modifier.border(1.dp,c.ink,RoundedCornerShape(28.dp))else Modifier).clickable(onClick=onClick).padding(14.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(if(draft.isNew)"新建草稿" else "修改草稿",Modifier.weight(1f),color=c.secondary,style=MaterialTheme.typography.labelSmall)
            Text(displayTime(draft.updatedAt),color=c.secondary,style=MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(10.dp))
        if(draft.content.isNotBlank())Markdown(draft.content,compact=true)else Text("附件记录",color=c.ink)
        if(draft.attachments.isNotEmpty()){Spacer(Modifier.height(10.dp));Text("${draft.attachments.count {it.isImage}} 张图片 · ${draft.attachments.count {it.isAudio}} 个音频",color=c.secondary,style=MaterialTheme.typography.labelSmall)}
        draft.error?.let {Text(it,color=c.danger,style=MaterialTheme.typography.bodySmall)}
    }
}

@Composable
private fun NoteTagStrip(s:MemoListState,vm:MemaoViewModel) {
    val tags=(s.tags.map {it.tag}+s.memos.flatMap {it.tags}+listOfNotNull(s.tag)).distinct()
    val scroll=rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top=10.dp)) {
        val viewport=maxWidth
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            TagChipRow(viewport) {
                NoteFilterChip("全部",s.tag==null&&!s.untagged,"tag:all") {vm.setTag(null)}
                NoteFilterChip("无标签",s.untagged,"filter:untagged") {vm.setUntagged(!s.untagged)}
                tags.forEach {tag->
                    NoteFilterChip("#$tag",s.tag==tag&&!s.untagged,"tag:$tag") {vm.setTag(if(s.tag==tag&&!s.untagged)null else tag)}
                }
            }
        }
    }
}

@Composable
private fun TagChipRow(viewport:Dp,content:@Composable ()->Unit) {
    Layout(content) { measurables, constraints ->
        val loose=Constraints(maxWidth=Constraints.Infinity, maxHeight=constraints.maxHeight)
        val placeables=measurables.map { it.measure(loose) }
        val height=placeables.maxOfOrNull { it.height } ?: 0
        val viewportPx=viewport.roundToPx()
        val end=16.dp.roundToPx()
        val peek=40.dp.roundToPx()
        val minStart=8.dp.roundToPx()
        var gap=8.dp.roundToPx()
        val minGap=2.dp.roundToPx()
        var start=16.dp.roundToPx()
        fun origins(): List<Int> {
            val xs=ArrayList<Int>(placeables.size)
            var x=start
            for(chip in placeables) {
                xs+=x
                x+=chip.width+gap
            }
            return xs
        }
        fun needed(xs: List<Int>): Int {
            for(index in xs.indices) {
                val x=xs[index]
                if(x>=viewportPx || x+placeables[index].width>viewportPx) {
                    val visible=viewportPx-x
                    return if(visible<peek) (peek-visible).coerceAtLeast(0) else 0
                }
            }
            return 0
        }
        var xs=origins()
        var shift=needed(xs)
        while(shift>start-minStart && gap>minGap) {
            gap-=1
            xs=origins()
            shift=needed(xs)
        }
        shift=shift.coerceAtMost((start-minStart).coerceAtLeast(0))
        var contentWidth=(start-shift)+end
        placeables.forEachIndexed { index, chip ->
            contentWidth+=chip.width
            if(index<placeables.lastIndex) contentWidth+=gap
        }
        layout(contentWidth.coerceAtLeast(viewportPx), height) {
            var x=start-shift
            placeables.forEach { chip ->
                chip.placeRelative(x, (height-chip.height)/2)
                x+=chip.width+gap
            }
        }
    }
}

@Composable
private fun NoteFilterChip(label:String,selected:Boolean,tag:String,onClick:()->Unit) {
    val colors=LocalMemaoColors.current
    val shape=RoundedCornerShape(18.dp)
    Box(
        Modifier.height(36.dp).then(if(selected)Modifier.clip(shape).background(colors.strong) else Modifier.memaoGlass(shape))
            .clickable(role=Role.Tab,onClick=onClick).semantics {this.selected=selected}.testTag(tag)
            .padding(horizontal=14.dp),
        contentAlignment=Alignment.Center,
    ) {
        Text(label,color=if(selected)colors.onStrong else colors.secondary,fontSize=14.sp,maxLines=1)
    }
}

@Composable
internal fun EmptyFeed(title:String,message:String,icon:MmIcon=MmIcon.NOTES,action:(@Composable ()->Unit)?=null) {
    val c=LocalMemaoColors.current
    Column(Modifier.fillMaxWidth().padding(vertical=64.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        LineIcon(icon,Modifier.size(MmIconSize.Empty),tint=c.onField);Spacer(Modifier.height(20.dp))
        Text(title,color=c.ink,style=MaterialTheme.typography.titleMedium);Spacer(Modifier.height(10.dp));Text(message,color=c.onField,style=MaterialTheme.typography.bodySmall)
        action?.let {Spacer(Modifier.height(16.dp));it()}
    }
}

@Composable
internal fun SkeletonRow() {
    val c=LocalMemaoColors.current
    Column(
        Modifier.fillMaxWidth().memaoGlass(MemoCardShape, content = true).padding(MemoCardPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.fillMaxWidth(.35f).height(8.dp).background(c.soft));Box(Modifier.fillMaxWidth().height(12.dp).background(c.soft));Box(Modifier.fillMaxWidth(.7f).height(12.dp).background(c.soft))
    }
}
