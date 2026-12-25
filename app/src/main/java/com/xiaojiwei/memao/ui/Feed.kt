package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.media.AudioState
import com.xiaojiwei.memao.model.Draft
import com.xiaojiwei.memao.model.Memo
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

fun displayTime(raw:String):String=runCatching {DateTimeFormatter.ofPattern("yyyy.MM.dd  HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(raw))}.getOrDefault(raw.take(16).replace('T',' '))
fun displayTime(raw:Long):String=displayTime(Instant.ofEpochMilli(raw).toString())
fun visibilityLabel(value:String):String=when(value){"PUBLIC"->"公开";"PROTECTED"->"受保护";else->"私密"}
fun visibilityIcon(value:String):MmIcon=when(value){"PUBLIC"->MmIcon.PUBLIC;"PROTECTED"->MmIcon.PROTECTED;else->MmIcon.LOCK}
internal val MemoCardSpacing = 10.dp
internal fun memoListContentPadding(bottomClearance: Dp = 0.dp, top: Dp = 0.dp) =
    PaddingValues(start = TabHorizontalInset, end = TabHorizontalInset, top = top, bottom = 8.dp + bottomClearance)

private val MemoCardShape = MmCorner.card
private val MemoCardPadding = PaddingValues(14.dp)
private val MemoHeaderHeight = 22.dp

@Composable
fun NotesPage(vm:MemaoViewModel,page:NotesViewModel,audio:AudioState,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean,bottomClearance:Dp=0.dp) {
    MemoListPage(vm,page,audio,onGallery,compact,bottomClearance)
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
fun DraftsPage(vm:MemaoViewModel,page:DraftsViewModel,compact:Boolean,bottomClearance:Dp=0.dp) {
    val drafts=page.state.drafts
    val shared=vm.state
    val c=LocalMemaoColors.current
    key(page.accountId) {
        TrackPageScroll(page)
        val topFade = rememberTopFade(page.listState)
        FloatingTopLayout(Modifier.fillMaxSize().testTag("feedPage"), topBar = { MmTopBar("草稿") }) { topInset ->
            if(!page.state.cacheReady)Box(Modifier.fillMaxSize())
            else LazyColumn(Modifier.fillMaxSize().testTag("feedList")
                .memaoEdgeFade(topInset, dockFadeInset(bottomClearance), topFade),state=page.listState,
                contentPadding=memoListContentPadding(bottomClearance, topInset + 8.dp),
                verticalArrangement=Arrangement.spacedBy(MemoCardSpacing)) {
                item(key="header") {
                    FeedCaption("草稿保存在这台设备")
                }
                shared.error?.let {error->item(key="error") {
                    StateBanner(error,error=true,action={MmButton("关闭提示",vm::dismissError)})
                }}
                if(drafts.isEmpty())item {EmptyFeed("还没有草稿","编辑未发送的内容会自动保存在这里。",MmIcon.DRAFT)}
                items(drafts,key={it.id}) {draft->DraftRow(draft,shared.editor?.id==draft.id,!shared.busy,{vm.editDraft(draft)},{vm.deleteDraft(draft)})}
            }
        }
    }
}

@Composable
private fun MemoListPage(vm:MemaoViewModel,page:MemoListViewModel,audio:AudioState,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean,bottomClearance:Dp=0.dp) {
    val s=page.state
    val shared=vm.state
    val c=LocalMemaoColors.current
    val notes=page.page==UiPage.NOTES
    val listState=page.listState
    val scope=rememberCoroutineScope()
    val backToTop=rememberBackToTop(listState)
    key(page.accountId,page.scrollKey) {
        TrackPageScroll(page)
        AutoLoadMore(page.listState,s,shared.offline,page::loadMore)
        s.memoToReveal?.let { name ->
            val index = s.memos.indexOfFirst { it.name == name }
            if (index >= 0) {
                val itemIndex = index + (if (shared.error == null) 0 else 1)
                LaunchedEffect(listState, name, itemIndex) {
                    listState.requestScrollToItem(itemIndex)
                    page.completeMemoReveal(name)
                }
            }
        }
        val refreshState=rememberPullToRefreshState()
        val topFade = rememberTopFade(page.listState)
        FloatingTopLayout(Modifier.fillMaxSize().testTag("feedPage"), topBar = {
            MmTopBar(page.page.title, onBack = if (notes) null else vm::back, compact = true, notice = s.savedNotice,
                onBackToTop = if (notes && backToTop) ({scope.launch {listState.animateScrollToItem(0)}}) else null,
                floatingAction = {
                if (notes) NoteTagFilter(s, vm::setTag, { vm.setUntagged(true) })
            }) {
                if(notes)MmGlassIcon(MmIcon.SEARCH,"搜索",Modifier.testTag("openSearch"),size=TabBarControlHeight,onClick=vm::openSearch)
            }
        }) { topInset ->
            Box(Modifier.fillMaxSize().clipToBounds().pullToRefresh(
                state=refreshState,isRefreshing=s.refreshing,enabled=!s.loading,onRefresh=page::pullRefresh,
            )) {
                Box(Modifier.fillMaxSize().memaoEdgeFade(topInset, dockFadeInset(bottomClearance), topFade)) {
                if(!s.cacheReady)Column(
                    Modifier.fillMaxSize().padding(memoListContentPadding(top = topInset + 8.dp)),
                    verticalArrangement = Arrangement.spacedBy(MemoCardSpacing),
                ) {
                    repeat(3) {SkeletonRow()}
                }
                else LazyColumn(Modifier.fillMaxSize().testTag("feedList").semantics {
                    if(!s.loading)customActions=listOf(CustomAccessibilityAction(if(notes)"刷新笔记" else "刷新归档") {page.pullRefresh();true})
                },state=page.listState,contentPadding=memoListContentPadding(bottomClearance, topInset + 8.dp),
                    verticalArrangement = Arrangement.spacedBy(MemoCardSpacing)) {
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
                        MemoRow(memo,shared.editor?.memoName==memo.name,audio,vm,onGallery,compact)
                    }
                    if(s.hasMore||s.memos.isNotEmpty())item {FeedFooter(s,shared.offline,page::loadMore)}
                }
                }
                PullToRefreshDefaults.Indicator(
                    state=refreshState,isRefreshing=s.refreshing,
                    modifier=Modifier.align(Alignment.TopCenter).padding(top = topInset + 8.dp).testTag("feedRefreshIndicator"),
                    containerColor=c.background,color=c.ink,
                )
            }
        }
    }
}

@Composable
internal fun AutoLoadMore(listState:LazyListState,state:MemoListState,offline:Boolean,onLoadMore:()->Unit) {
    val endReached by remember(listState) {
        derivedStateOf {
            val info=listState.layoutInfo
            info.visibleItemsInfo.lastOrNull()?.index==info.totalItemsCount-1
        }
    }
    LaunchedEffect(endReached,state.loading,state.hasMore,state.error,offline) {
        if(endReached&&state.hasMore&&!state.loading&&state.error==null&&!offline)onLoadMore()
    }
}

private val FeedFooterHeight = 20.dp

@Composable
internal fun FeedFooter(state:MemoListState,offline:Boolean,onRetry:()->Unit) {
    val c=LocalMemaoColors.current
    Box(Modifier.fillMaxWidth().padding(top=16.dp,bottom=4.dp).heightIn(min=FeedFooterHeight),contentAlignment=Alignment.Center) {
        when {
            !state.hasMore||offline->Text(if(offline)"以上为已缓存内容" else "已显示全部记录",color=c.secondary,fontSize=12.sp,textAlign=TextAlign.Center)
            state.error!=null->Row(Modifier.clip(MmCorner.widget).clickable(role=Role.Button,onClick=onRetry).padding(horizontal=12.dp)) {
                Text("加载失败，",color=c.secondary,fontSize=12.sp)
                Text("点此重试",color=c.ink,fontSize=12.sp,fontWeight=FontWeight.Medium)
            }
            else->CircularProgressIndicator(Modifier.size(16.dp),color=c.secondary)
        }
    }
}

@Composable
internal fun MemoRow(memo:Memo,selected:Boolean,audio:AudioState,vm:MemaoViewModel,onGallery:(List<MediaDisplay>,Int)->Unit,compact:Boolean) {
    val c=LocalMemaoColors.current
    val clipboard=LocalClipboardManager.current
    val shared=vm.state
    var menuOpen by remember {mutableStateOf(false)}
    var deleting by remember {mutableStateOf(false)}
    val edit={if(!shared.busy)vm.editMemo(memo)}
    val noteTextStyle = memoBodyTextStyle()
    val headerTextStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
    Column(
        Modifier.fillMaxWidth().testTag("memoCard:${memo.name}")
            .memaoGlass(MemoCardShape, content = true)
            .then(if (selected) Modifier.border(1.dp, c.ink, MemoCardShape) else Modifier)
            .padding(MemoCardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = MemoHeaderHeight).testTag("memoHeader:${memo.name}"),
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
                    modifier = Modifier.size(width = 28.dp, height = MemoHeaderHeight).testTag("memoActions:${memo.name}")
                        .clickable(role = Role.Button) { menuOpen = true }
                        .semantics { contentDescription = "笔记操作" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(MmIcon.MORE, Modifier.size(15.dp), c.memoMetadata)
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false},shape=MmCorner.widget,containerColor=c.background) {
                    DropdownMenuItem(text={Text("编辑",color=c.ink)},leadingIcon={LineIcon(MmIcon.EDIT)},enabled=!shared.busy,onClick={menuOpen=false;edit()})
                    DropdownMenuItem(text={Text("复制正文",color=c.ink)},leadingIcon={LineIcon(MmIcon.COPY)},onClick={menuOpen=false;clipboard.setText(AnnotatedString(memo.content));vm.notify("已复制正文")})
                    DropdownMenuItem(text={Text(if(memo.archived)"取消归档" else "归档笔记",color=c.ink)},leadingIcon={LineIcon(if(memo.archived)MmIcon.UNARCHIVE else MmIcon.ARCHIVE)},enabled=!shared.busy,onClick={menuOpen=false;vm.archiveMemo(memo)})
                    DropdownMenuItem(text={Text("删除笔记",color=c.danger)},leadingIcon={LineIcon(MmIcon.DELETE,tint=c.danger)},enabled=!shared.busy,onClick={menuOpen=false;deleting=true})
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().testTag("memo:${memo.name}")
            .pointerInput(memo,shared.busy) {
                detectTapGestures(onLongPress={edit()})
            }.semantics {
                onLongClick(label="编辑笔记") {edit();true}
            }) {
            if(memo.content.isNotBlank())MemoMarkdown(memo.content,edit,compact=compact,tags=memo.tags,onTagClick=vm::filterByBodyTag)
            else Text(if(memo.attachments.any {it.isImage})"图片记录" else "音频记录",color=c.secondary,style=noteTextStyle)
        }
        if(memo.attachments.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            AttachmentList(memo.attachments.map(vm::media),audio,{vm.loadMedia(it)},{vm.loadMedia(it,true)},vm.audio::seekTo,onGallery,feedLayout=true)
        }
    }
    if (deleting) {
        MmDialog(
            title = "删除这条笔记？",
            message = "这条笔记、关联附件和所有评论及回复都会被删除。",
            onDismiss = { deleting = false },
            confirmLabel = "删除笔记",
            danger = true,
            onConfirm = { deleting = false; vm.deleteMemo(memo) },
        )
    }
}

@Composable
private fun DraftRow(draft:Draft,selected:Boolean,enabled:Boolean,onClick:()->Unit,onDelete:()->Unit) {
    val c=LocalMemaoColors.current
    var menuOpen by remember {mutableStateOf(false)}
    var deleting by remember {mutableStateOf(false)}
    val headerTextStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
    Column(Modifier.fillMaxWidth().testTag("draft:${draft.id}").memaoGlass(MemoCardShape, content=true).then(if(selected)Modifier.border(1.dp,c.ink,MemoCardShape)else Modifier).clickable(enabled=enabled,onClick=onClick).padding(MemoCardPadding)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = MemoHeaderHeight),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if(draft.isNew)"新建草稿" else "修改草稿",color=c.memoMetadata,style=headerTextStyle,maxLines=1)
                Text(displayTime(draft.updatedAt),Modifier.weight(1f),color=c.memoMetadata,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Box {
                Box(
                    Modifier.size(width = 28.dp, height = MemoHeaderHeight).testTag("draftActions:${draft.id}")
                        .clickable(role = Role.Button) { menuOpen = true }
                        .semantics { contentDescription = "草稿操作" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(MmIcon.MORE, Modifier.size(15.dp), c.memoMetadata)
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false},shape=MmCorner.widget,containerColor=c.background) {
                    DropdownMenuItem(
                        text={Text("删除草稿",color=c.danger)},
                        leadingIcon={LineIcon(MmIcon.DELETE,tint=c.danger)},
                        enabled=enabled,
                        onClick={menuOpen=false;deleting=true},
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        if(draft.content.isNotBlank())Markdown(draft.content)else Text("附件记录",color=c.ink)
        if (draft.attachments.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val counts = listOfNotNull(
                draft.attachments.count { it.isImage }.takeIf { it > 0 }?.let { "$it 张图片" },
                draft.attachments.count { it.isAudio }.takeIf { it > 0 }?.let { "$it 个音频" },
                draft.attachments.count { !it.isImage && !it.isAudio }.takeIf { it > 0 }?.let { "$it 个附件" },
            )
            Box(
                Modifier.heightIn(min = 26.dp).clip(MmCorner.circle)
                    .background(c.ink.copy(alpha = .06f)).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(counts.joinToString(" · "), color = c.memoMetadata, fontSize = 13.sp)
            }
        }
        draft.error?.let {Text(it,color=c.danger,style=MaterialTheme.typography.bodySmall)}
    }
    if (deleting) {
        MmDialog(
            title = "删除这份草稿？",
            message = "这份草稿及其未被其他内容使用的附件将被删除。",
            onDismiss = { deleting = false },
            confirmLabel = "删除草稿",
            danger = true,
            onConfirm = { deleting = false; onDelete() },
        )
    }
}

@Composable
private fun FeedCaption(text: String) {
    Text(text, Modifier.padding(horizontal = 8.dp), color = LocalMemaoColors.current.secondary, fontSize = 13.sp)
}

@Composable
internal fun EmptyFeed(title:String,message:String,icon:MmIcon=MmIcon.NOTES,action:(@Composable ()->Unit)?=null) {
    val c=LocalMemaoColors.current
    Column(Modifier.fillMaxWidth().padding(vertical=64.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        LineIcon(icon,Modifier.size(MmIconSize.Empty),tint=c.secondary);Spacer(Modifier.height(20.dp))
        Text(title,color=c.ink,style=MaterialTheme.typography.titleMedium);Spacer(Modifier.height(10.dp));Text(message,color=c.secondary,style=MaterialTheme.typography.bodySmall)
        action?.let {Spacer(Modifier.height(16.dp));it()}
    }
}

@Composable
internal fun SkeletonRow() {
    val c=LocalMemaoColors.current
    Column(
        Modifier.fillMaxWidth().memaoGlass(MemoCardShape, content = true).padding(MemoCardPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth(.35f).height(8.dp).background(c.soft));Box(Modifier.fillMaxWidth().height(12.dp).background(c.soft));Box(Modifier.fillMaxWidth(.7f).height(12.dp).background(c.soft))
    }
}
