package com.xiaojiwei.memao.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import com.xiaojiwei.memao.model.ThemeMode
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import com.xiaojiwei.memao.ui.theme.MemaoTheme

internal val DockButtonSize = 52.dp
internal val DockBottomInset = 8.dp

private const val TabTransitionEnterMillis = 180
private const val TabTransitionExitMillis = 140
private const val PageTransitionEnterMillis = 240
private const val PageTransitionExitMillis = 180
private const val EditorTransitionEnterMillis = 240
private const val EditorTransitionExitMillis = 180
private const val DockTransitionEnterMillis = 200
private const val DockTransitionExitMillis = 160

private val DockPages = setOf(UiPage.NOTES, UiPage.DRAFTS, UiPage.SETTINGS)

private sealed interface ScreenTarget {
    val contentKey: Any

    data class Page(val page: UiPage, val depth: Int) : ScreenTarget {
        override val contentKey: Any get() = page
    }

    data object Editor : ScreenTarget {
        override val contentKey: Any get() = this
    }
}

private fun pageDepth(page: UiPage, canLeaveLogin: Boolean): Int = when (page) {
    UiPage.NOTES, UiPage.DRAFTS, UiPage.SETTINGS -> 0
    UiPage.SEARCH, UiPage.ARCHIVE, UiPage.SYNC, UiPage.TEMPLATES, UiPage.AI_SETTINGS, UiPage.ACCOUNTS -> 1
    UiPage.LOGIN -> if (canLeaveLogin) 2 else 0
}

private fun AnimatedContentTransitionScope<ScreenTarget>.screenTransitionSpec(): ContentTransform {
    val from = initialState
    val to = targetState
    val transform = when {
        to is ScreenTarget.Editor -> {
            val enter = fadeIn(tween(EditorTransitionEnterMillis, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(EditorTransitionEnterMillis, easing = FastOutSlowInEasing)) { it / 12 }
            val exit = fadeOut(tween(EditorTransitionExitMillis, easing = FastOutSlowInEasing))
            ContentTransform(enter, exit, targetContentZIndex = 1f)
        }
        from is ScreenTarget.Editor -> {
            val enter = fadeIn(tween(EditorTransitionEnterMillis, easing = FastOutSlowInEasing))
            val exit = fadeOut(tween(EditorTransitionExitMillis, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(EditorTransitionExitMillis, easing = FastOutSlowInEasing)) { it / 12 }
            ContentTransform(enter, exit, targetContentZIndex = 0f)
        }
        from is ScreenTarget.Page && to is ScreenTarget.Page && to.depth > from.depth -> {
            val enter = fadeIn(tween(PageTransitionEnterMillis, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(PageTransitionEnterMillis, easing = FastOutSlowInEasing)) { it / 6 }
            val exit = fadeOut(tween(PageTransitionExitMillis, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(PageTransitionExitMillis, easing = FastOutSlowInEasing)) { -it / 10 }
            ContentTransform(enter, exit, targetContentZIndex = 1f)
        }
        from is ScreenTarget.Page && to is ScreenTarget.Page && to.depth < from.depth -> {
            val enter = fadeIn(tween(PageTransitionEnterMillis, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(PageTransitionEnterMillis, easing = FastOutSlowInEasing)) { -it / 10 }
            val exit = fadeOut(tween(PageTransitionExitMillis, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(PageTransitionExitMillis, easing = FastOutSlowInEasing)) { it / 6 }
            ContentTransform(enter, exit, targetContentZIndex = 0f)
        }
        else -> {
            fadeIn(tween(TabTransitionEnterMillis, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(TabTransitionExitMillis, easing = FastOutSlowInEasing))
        }
    }
    return transform using SizeTransform(clip = false)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun MemaoApp(vm:MemaoViewModel,onPasswordConnect:((String,String,String)->Unit)?=null,onConnect:(String,String)->Unit) {
    val s=vm.state
    val dark=when(s.settings.theme){
        ThemeMode.DARK->true
        ThemeMode.LIGHT->false
        ThemeMode.SYSTEM->androidx.compose.foundation.isSystemInDarkTheme()
    }
    val view=LocalView.current
    SideEffect {
        activityOf(view.context)?.window?.let {window->
            WindowCompat.getInsetsController(window,view).apply {
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
    }
    MemaoTheme(dark, s.settings.palette) {
        val owner=LocalLifecycleOwner.current
        DisposableEffect(owner,vm) {
            owner.lifecycle.addObserver(vm.audio)
            val observer=LifecycleEventObserver {_,event->if(event==Lifecycle.Event.ON_STOP)vm.flushOnStop()}
            owner.lifecycle.addObserver(observer)
            onDispose {owner.lifecycle.removeObserver(vm.audio);owner.lifecycle.removeObserver(observer)}
        }
        val keyboard=LocalSoftwareKeyboardController.current
        val imeVisible=WindowInsets.isImeVisible
        Box(Modifier.fillMaxSize()) {
            val showDetail = s.editor != null
            val gallery = s.gallery
            val showDock = s.accountId != null && !showDetail && gallery == null && s.page in DockPages
            val dockTransition = updateTransition(targetState = showDock, label = "phoneDock")
            val dockBackdrop = if (dockTransition.currentState || dockTransition.targetState) rememberGlassBackdrop() else null
            val dockHeight = maxOf(DockButtonSize, 32.dp + with(LocalDensity.current) { 14.sp.toDp() })
            val tabDockClearance = dockHeight + DockBottomInset + EdgeFadeBand + 8.dp
            var lastDockPage by remember { mutableStateOf(UiPage.NOTES) }
            if (s.page in DockPages) lastDockPage = s.page
            var lastEditor by remember { mutableStateOf<EditorSnapshot?>(null) }
            val activeDraft = s.editor
            val activeInput = vm.editorInput
            if (activeDraft != null && activeInput != null) {
                lastEditor = EditorSnapshot(activeDraft, activeInput, s.preview)
            }
            val screenTarget = when {
                s.page == UiPage.LOGIN -> ScreenTarget.Page(UiPage.LOGIN, pageDepth(UiPage.LOGIN, vm.canLeaveLogin))
                showDetail -> ScreenTarget.Editor
                else -> ScreenTarget.Page(s.page, pageDepth(s.page, vm.canLeaveLogin))
            }
            val screenTransition = updateTransition(targetState = screenTarget, label = "screenTransition")
            val screenSettled = screenTransition.currentState == screenTransition.targetState && !screenTransition.isRunning
            var templatesOpen by remember {mutableStateOf(false)}
            BackHandler(templatesOpen||s.editor!=null||s.preparingMemo!=null||s.page==UiPage.SEARCH||s.page==UiPage.ARCHIVE||s.page==UiPage.ACCOUNTS||s.page==UiPage.SYNC||s.page==UiPage.TEMPLATES||s.page==UiPage.AI_SETTINGS||(s.page==UiPage.LOGIN&&vm.canLeaveLogin)) {
                if(templatesOpen)templatesOpen=false
                else if(imeVisible)keyboard?.hide() else vm.back()
            }
            val audio by vm.audio.state.collectAsStateWithLifecycle()
            val showGallery:(List<MediaDisplay>,Int)->Unit=vm::showGallery
            Column(
                Modifier.fillMaxSize().then(dockBackdrop?.source() ?: Modifier)
                    .memaoAtmosphere().safeSystemPadding(),
            ) {
                screenTransition.AnimatedContent(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = { screenTransitionSpec() },
                    contentKey = { it.contentKey },
                ) { target ->
                    when (target) {
                        ScreenTarget.Editor -> EditorPage(
                            vm, audio, showGallery, fallback = lastEditor, transitionSettled = screenSettled,
                        )
                        is ScreenTarget.Page -> when (target.page) {
                            UiPage.LOGIN -> LoginPage(
                                s, onConnect, if (vm.canLeaveLogin) ({ vm.back() }) else null, Modifier.fillMaxSize(),
                                onPasswordConnect, onMethodChange = { vm.loginError(null) },
                            )
                            UiPage.ACCOUNTS -> AccountsPage(vm, Modifier.fillMaxSize())
                            UiPage.SETTINGS -> SettingsPage(vm, Modifier.fillMaxSize(), bottomClearance = tabDockClearance)
                            UiPage.SYNC -> SyncPage(vm, Modifier.fillMaxSize())
                            UiPage.TEMPLATES -> TemplatesPage(vm, Modifier.fillMaxSize())
                            UiPage.AI_SETTINGS -> AiSettingsPage(vm, Modifier.fillMaxSize())
                            UiPage.DRAFTS -> DraftsPage(vm, vm.drafts, false, bottomClearance = tabDockClearance)
                            UiPage.ARCHIVE -> ArchivePage(vm, vm.archive, audio, showGallery, false)
                            UiPage.SEARCH -> SearchPage(
                                vm, vm.search, audio, showGallery, false,
                                transitionSettled = screenSettled && s.page == UiPage.SEARCH,
                            )
                            UiPage.NOTES -> NotesPage(vm, vm.notes, audio, showGallery, false, bottomClearance = tabDockClearance)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxSize().safeSystemPadding().testTag("navigationShell")) {
                dockTransition.AnimatedVisibility(
                    visible = { it },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(
                        start = TabHorizontalInset, end = TabHorizontalInset, bottom = DockBottomInset,
                    ),
                    enter = fadeIn(tween(DockTransitionEnterMillis, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(DockTransitionEnterMillis, easing = FastOutSlowInEasing)) { it / 2 },
                    exit = fadeOut(tween(DockTransitionExitMillis, easing = FastOutSlowInEasing)) +
                        slideOutVertically(tween(DockTransitionExitMillis, easing = FastOutSlowInEasing)) { it / 2 },
                ) {
                    dockBackdrop?.let { backdrop ->
                        PhoneDock(s, lastDockPage, showDock, vm, dockHeight, backdrop, { templatesOpen = true })
                    }
                }
                TemplateBubbleOverlay(
                    templatesOpen, s.templates,
                    onDismiss={templatesOpen=false},
                    onPick={template->templatesOpen=false;vm.newDraftFromTemplate(template)},
                    onManage={templatesOpen=false;vm.navigate(UiPage.SETTINGS)},
                )
                val toastTopOffset = when {
                    showDetail -> 70.dp
                    s.page == UiPage.LOGIN && !vm.canLeaveLogin -> 16.dp
                    else -> 56.dp
                }
                MessageNotice(
                    message = s.message,
                    messageId = s.messageId,
                    onDismiss = vm::dismissMessage,
                    modifier = Modifier.align(Alignment.TopCenter)
                        .padding(top = toastTopOffset, start = 16.dp, end = 16.dp),
                )
                if(gallery!=null) {
                    val current=gallery
                    val items=current.first.map {it.copy(file=s.files[it.key]?:it.file,loading=it.key in s.loadingFiles)}
                    ImageGallery(items,current.second,{vm.loadMedia(it)},vm::closeGallery)
                }
            }
        }
    }
}

@Composable
private fun PhoneDock(
    s: MemaoUiState,
    selectedPage: UiPage,
    interactive: Boolean,
    vm: MemaoViewModel,
    height: Dp,
    backdrop: GlassBackdrop,
    onTemplates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMemaoColors.current
    val canCreate = s.accountId != null && !s.sending && !s.importing
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.weight(1f).height(height)
                .memaoDockGlass(MmCorner.circle, backdrop).padding(3.dp),
        ) {
            DockDestination("笔记", MmIcon.NOTES, "navNotes", selectedPage == UiPage.NOTES, interactive) { vm.navigate(UiPage.NOTES) }
            DockDestination("草稿", MmIcon.DRAFT, "navDrafts", selectedPage == UiPage.DRAFTS, interactive) { vm.navigate(UiPage.DRAFTS) }
            DockDestination("设置", MmIcon.SETTINGS, "navSettings", selectedPage == UiPage.SETTINGS, interactive) { vm.navigate(UiPage.SETTINGS) }
        }
        Box(
            Modifier.size(DockButtonSize).alpha(if (canCreate) 1f else .4f)
                .memaoFloatingAction(MmCorner.circle)
                .combinedClickable(enabled = interactive && canCreate, role = Role.Button, onClick = vm::newDraft, onLongClick = onTemplates)
                .testTag("newMemo").semantics {contentDescription="记录";onLongClick(label="从模板创建"){onTemplates();true}},
            contentAlignment=Alignment.Center,
        ) {
            LineIcon(MmIcon.PLUS,tint=colors.action.content)
        }
    }
}

@Composable
private fun RowScope.DockDestination(label: String, icon: MmIcon, tag: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalMemaoColors.current
    val tint = if (selected) colors.action.selectedContent else colors.secondary
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(MmCorner.circle)
            .then(if (selected) Modifier.background(colors.action.selected) else Modifier)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick).semantics { this.selected = selected }.testTag(tag)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        LineIcon(icon, Modifier.size(20.dp), tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp), maxLines = 1)
    }
}

@Composable
private fun Modifier.safeSystemPadding(): Modifier =
    windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))

private tailrec fun activityOf(context:Context):Activity?=when(context) {
    is Activity->context
    is ContextWrapper->activityOf(context.baseContext)
    else->null
}

private const val ToastEnterMillis = 200
private const val ToastExitMillis = 150
private const val ToastShortDurationMillis = 2200L
private const val ToastLongDurationMillis = 3200L
private const val ToastLongThresholdChars = 12
private val ToastMinWidth = 88.dp
private val ToastMaxWidth = 340.dp
private val ToastMinHeight = 40.dp
private val ToastEnterOffset = 12.dp
private val ToastExitOffset = 8.dp
private val ToastDismissSwipeDistance = 24.dp

@Composable
internal fun MessageNotice(
    message: String?,
    messageId: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalMemaoColors.current
    val density = LocalDensity.current
    val enterOffsetPx = with(density) { ToastEnterOffset.roundToPx() }
    val exitOffsetPx = with(density) { ToastExitOffset.roundToPx() }
    val dismissSwipePx = with(density) { ToastDismissSwipeDistance.toPx() }
    var displayed by remember { mutableStateOf("") }
    if (message != null) displayed = message
    var dragY by remember(messageId) { mutableFloatStateOf(0f) }

    LaunchedEffect(message, messageId) {
        if (message != null) {
            kotlinx.coroutines.delay(
                if (message.length > ToastLongThresholdChars) ToastLongDurationMillis else ToastShortDurationMillis,
            )
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = fadeIn(tween(ToastEnterMillis, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(ToastEnterMillis, easing = FastOutSlowInEasing)) { -enterOffsetPx } +
            scaleIn(tween(ToastEnterMillis, easing = FastOutSlowInEasing), initialScale = 0.96f),
        exit = fadeOut(tween(ToastExitMillis, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(ToastExitMillis, easing = FastOutSlowInEasing)) { -exitOffsetPx },
    ) {
        Box(
            Modifier.graphicsLayer { translationY = dragY }
                .widthIn(min = ToastMinWidth, max = ToastMaxWidth)
                .heightIn(min = ToastMinHeight)
                .shadow(10.dp, MmCorner.card, clip = false, ambientColor = c.toastShadow, spotColor = c.toastShadow)
                .shadow(2.dp, MmCorner.card, clip = false, ambientColor = c.toastShadowNear, spotColor = c.toastShadowNear)
                .clip(MmCorner.card)
                .background(c.strong)
                .border(1.dp, c.toastRim, MmCorner.card)
                .pointerInput(messageId) {
                    detectVerticalDragGestures(
                        onDragCancel = { dragY = 0f },
                        onDragEnd = {
                            if (dragY <= -dismissSwipePx) onDismiss()
                            dragY = 0f
                        },
                        onVerticalDrag = { _, dragAmount ->
                            dragY = (dragY + dragAmount).coerceAtMost(0f)
                        },
                    )
                }
                .clickable(onClickLabel = "关闭提示", onClick = onDismiss)
                .testTag("messageToast")
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                displayed,
                color = c.onStrong,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StateBanner(title:String,message:String?=null,error:Boolean=false,action:(@Composable ()->Unit)?=null) {
    val c=LocalMemaoColors.current
    Row(Modifier.fillMaxWidth().background(c.soft).padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,color=if(error)c.danger else c.ink,style=MaterialTheme.typography.bodySmall)
            message?.let {Text(it,color=c.secondary,style=MaterialTheme.typography.labelSmall)}
        }
        action?.invoke()
    }
}
