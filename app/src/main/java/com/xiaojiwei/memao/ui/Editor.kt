package com.xiaojiwei.memao.ui

import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.media.AudioState
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val EditorBarButtonSize = 44.dp

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun EditorPage(
    vm: MemaoViewModel,
    audio: AudioState,
    onGallery: (List<MediaDisplay>, Int) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
    val s=vm.state;val draft=s.editor?:return@BoxWithConstraints;val c=LocalMemaoColors.current
    val input=vm.editorInput?:return@BoxWithConstraints
    val context=LocalContext.current
    val keyboard=LocalSoftwareKeyboardController.current
    val scope=rememberCoroutineScope()
    val focus=remember {FocusRequester()}
    LaunchedEffect(input,s.preview) {
        if(!s.preview){focus.requestFocus();if(vm.consumeEditorFocus(draft.id))keyboard?.show()}
    }
    val images=rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {uris->vm.importFiles(uris)}
    val audioPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->vm.importFiles(listOfNotNull(uri))}
    var addTag by rememberSaveable(draft.id) {mutableStateOf(false)}
    var moreToolsExpanded by rememberSaveable(draft.id, s.preview) { mutableStateOf(false) }
    var removing by remember {mutableStateOf<MediaDisplay?>(null)}
    val editable=!s.sending&&!s.importing
    val toolColumns = if (maxWidth >= 360.dp && LocalDensity.current.fontScale <= 1.15f) 3 else 2
    val toolTrayMaxHeight = maxHeight / 2
    val writingStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 28.sp)
    BackHandler(enabled = moreToolsExpanded && !WindowInsets.isImeVisible) { moreToolsExpanded = false }

    fun format(prefix: String, suffix: String = "") {
        moreToolsExpanded = false
        vm.format(prefix, suffix)
        focus.requestFocus()
    }

    Column(Modifier.fillMaxSize()) {
        FloatingTopLayout(Modifier.weight(1f), topBar = {
            Column {
                MmTopBar(
                    if (draft.isNew) "新的记录" else "编辑记录",
                    vm::back,
                    titleAction = {
                        Box(
                            Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable(enabled = editable, role = Role.Button) {
                                    if (!s.preview) keyboard?.hide()
                                    moreToolsExpanded = false
                                    vm.togglePreview()
                                }.padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(if (s.preview) "编辑" else "预览", color = c.secondary, fontSize = 13.sp)
                        }
                    },
                ) {
                    val canSave = editable && !draft.empty
                    val saveSurface = if (canSave) Modifier.memaoFloatingAction(MmCorner.circle) else Modifier.memaoFloatingGlass(MmCorner.circle)
                    Box(
                        Modifier.heightIn(min = 52.dp).then(saveSurface)
                            .clickable(enabled = canSave, role = Role.Button) {
                                keyboard?.hide()
                                vm.saveNote()
                            }
                            .testTag("sendMemo").padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("保存", color = if (canSave) c.action.content else c.secondary, fontSize = 15.sp)
                    }
                }
                s.error?.let {
                    StateBanner(it, error = true, action = { MmIconButton(MmIcon.CLOSE, "关闭错误提示", onClick = vm::dismissError) })
                }
            }
        }) { topInset ->
            key(input,s.preview) {
                val scrollKey="editor:${draft.id}:${s.preview}"
                val scroll=rememberScrollState(vm.scroll(scrollKey).second)
                LaunchedEffect(scroll){snapshotFlow {scroll.value}.distinctUntilChanged().collect {vm.saveScroll(scrollKey,0,it)}}
                Column(
                    Modifier.fillMaxSize().padding(top = topInset)
                        .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 10.dp)
                        .memaoGlass(MmCorner.panel, content = true),
                ) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (s.preview) {
                            if (draft.content.isNotBlank()) Markdown(draft.content)
                            else if (draft.attachments.isEmpty()) Text("预览会显示在这里", color = c.secondary, style = MaterialTheme.typography.bodyMedium)
                        } else BasicTextField(
                            state = input,
                            modifier = Modifier.fillMaxWidth().heightIn(min = if (draft.attachments.isEmpty()) 180.dp else 44.dp)
                                .focusRequester(focus).testTag("editorBody"),
                            enabled = editable,
                            textStyle = writingStyle.copy(color = c.ink),
                            cursorBrush = SolidColor(c.ink),
                            decorator = { inner ->
                                Box {
                                    if (input.text.isEmpty()) Text("记下此刻的想法…", color = c.secondary, style = writingStyle)
                                    inner()
                                }
                            },
                        )
                        if (draft.attachments.isNotEmpty()) {
                            AttachmentList(draft.attachments.map(vm::media), audio, { vm.loadMedia(it) }, { vm.loadMedia(it, true) }, vm.audio::seekTo, onGallery,
                                onRemove = if (editable) ({ item -> removing = item }) else null)
                        }
                    }
                    if (moreToolsExpanded) {
                        EditorToolTray(
                            preview = s.preview,
                            editable = editable,
                            columns = toolColumns,
                            maxHeight = toolTrayMaxHeight,
                            onShortcut = { format(it.prefix, it.suffix) },
                            onAudio = {
                                moreToolsExpanded = false
                                scope.launch {
                                    if (vm.prepareAttachmentImport()) audioPicker.launch(arrayOf("audio/*"))
                                }
                            },
                            onPaste = {
                                moreToolsExpanded = false
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                val clip = clipboard.primaryClip
                                val uris = if (clip == null) emptyList() else (0 until clip.itemCount).mapNotNull { index ->
                                    clip.getItemAt(index).uri
                                }.filter { uri ->
                                    runCatching { context.contentResolver.getType(uri)?.startsWith("image/") == true }.getOrDefault(false)
                                }
                                if (uris.isEmpty()) vm.notify("剪贴板中没有可读取的图片。")
                                else scope.launch { if (vm.prepareAttachmentImport()) vm.importFiles(uris) }
                            },
                            onTag = {
                                moreToolsExpanded = false
                                addTag = true
                            },
                        )
                    }
                    EditorToolbar(
                        preview = s.preview,
                        editable = editable,
                        moreExpanded = moreToolsExpanded,
                        status = when {
                            s.sending -> "保存中…"
                            s.importing -> "正在保存附件…"
                            s.saveError != null -> "草稿保存失败"
                            s.saving -> "正在保存草稿…"
                            draft.empty -> "尚无内容"
                            s.editorUnchanged -> "未修改"
                            else -> "草稿已保存到本机"
                        },
                        statusError = s.saveError != null,
                        onFormat = { prefix, suffix -> format(prefix, suffix) },
                        onImage = {
                            moreToolsExpanded = false
                            scope.launch {
                                if (vm.prepareAttachmentImport()) {
                                    images.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            }
                        },
                        onToggleMore = { moreToolsExpanded = !moreToolsExpanded },
                    )
                }
            }
        }
        s.saveError?.let {
            StateBanner(it, error = true, action = {
                MmButton("重试保存", vm::retrySave, Modifier.testTag("retryEditorSave"), enabled = editable)
            })
        }
    }
    if (addTag) {
        val offline = s.offline || vm.notes.state.offline
        val cachedTags by produceState(emptyList<String>(), draft.accountId, offline) {
            value = if (offline) vm.cachedEditorTags(draft.accountId) else emptyList()
        }
        val tags = s.tags.map { it.tag } + cachedTags + vm.notes.state.memos.flatMap { it.tags } + draft.baseMemo?.tags.orEmpty()
        EditorTagDialog(tags, onDismiss = { addTag = false }, onAdd = { tag ->
            vm.addTag(tag)
            addTag = false
        })
    }
    removing?.let {item->MmDialog("移除附件？","此附件将从当前草稿中移除。",onDismiss={removing=null},
        actions={MmButton("取消",{removing=null});MmButton("移除",{vm.removeAttachment(item.key);removing=null},danger=true)})}
}

@Composable
private fun EditorToolbar(
    preview: Boolean,
    editable: Boolean,
    moreExpanded: Boolean,
    status: String,
    statusError: Boolean,
    onFormat: (String, String) -> Unit,
    onImage: () -> Unit,
    onToggleMore: () -> Unit,
) {
    val c = LocalMemaoColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("editorToolbar")) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        Row(Modifier.fillMaxWidth().height(EditorBarButtonSize), verticalAlignment = Alignment.CenterVertically) {
            if (!preview) {
                EditorSymbolButton("#", "标题", editable) { onFormat("# ", "") }
                EditorSymbolButton("-", "无序列表", editable) { onFormat("- ", "") }
            }
            EditorToolButton(MmIcon.IMAGE, "添加图片", editable, onClick = onImage)
            EditorToolButton(
                if (moreExpanded) MmIcon.DOWN else MmIcon.MORE,
                if (moreExpanded) "收起更多工具" else "更多工具",
                editable,
                selected = moreExpanded,
                onClick = onToggleMore,
            )
            Text(
                status,
                Modifier.weight(1f).padding(start = 8.dp).testTag("editorSaveStatus")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = if (statusError) c.danger else c.secondary,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.End,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EditorToolTray(
    preview: Boolean,
    editable: Boolean,
    columns: Int,
    maxHeight: Dp,
    onShortcut: (MarkdownShortcut) -> Unit,
    onAudio: () -> Unit,
    onPaste: () -> Unit,
    onTag: () -> Unit,
) {
    val c = LocalMemaoColors.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(MmCorner.row).background(c.soft).heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState()).padding(6.dp)
            .testTag("editorMoreTools"),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!preview) {
                for (shortcut in foldedMarkdownTools) {
                    EditorToolTile(shortcut.icon, shortcut.label, editable, Modifier.weight(1f)) {
                        onShortcut(shortcut)
                    }
                }
            }
            EditorToolTile(MmIcon.AUDIO, "音频", editable, Modifier.weight(1f), onClick = onAudio)
            EditorToolTile(MmIcon.PASTE, "粘贴图片", editable, Modifier.weight(1f), onClick = onPaste)
            EditorToolTile(MmIcon.TAG, "标签", editable, Modifier.weight(1f), onClick = onTag)
        }
    }
}

@Composable
private fun EditorToolTile(
    icon: MmIcon,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalMemaoColors.current
    Row(
        modifier.heightIn(min = EditorBarButtonSize).alpha(if (enabled) 1f else .4f).clip(MmCorner.widget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon, Modifier.size(18.dp), tint = c.ink)
        Text(label, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EditorToolButton(
    icon: MmIcon,
    label: String,
    enabled: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalMemaoColors.current
    Box(
        Modifier.size(EditorBarButtonSize).alpha(if (enabled) 1f else .35f).clip(MmCorner.circle)
            .then(if (selected) Modifier.background(c.soft) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, tint = c.ink)
    }
}

@Composable
private fun EditorSymbolButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(EditorBarButtonSize).alpha(if (enabled) 1f else .35f).clip(MmCorner.circle)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol, Modifier.clearAndSetSemantics {}, color = LocalMemaoColors.current.ink,
            fontSize = 16.sp, lineHeight = 24.sp,
        )
    }
}

private data class MarkdownShortcut(val icon: MmIcon, val label: String, val prefix: String, val suffix: String = "")

private val foldedMarkdownTools = listOf(
    MarkdownShortcut(MmIcon.BOLD, "粗体", "**", "**"),
    MarkdownShortcut(MmIcon.ITALIC, "斜体", "*", "*"),
    MarkdownShortcut(MmIcon.ORDERED_LIST, "有序列表", "1. "),
    MarkdownShortcut(MmIcon.QUOTE, "引用", "> "),
    MarkdownShortcut(MmIcon.LINK, "链接", "[", "](https://)"),
    MarkdownShortcut(MmIcon.TASK_LIST, "待办列表", "- [ ] "),
)
