package com.xiaojiwei.memao.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.layout.Layout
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import com.xiaojiwei.memao.model.ThemeMode
import com.xiaojiwei.memao.media.AudioState
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import com.xiaojiwei.memao.ui.theme.MemaoTheme
import kotlinx.coroutines.launch

internal val DockButtonSize = 52.dp
internal val DockBottomInset = 8.dp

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
            val showDetail=s.editor!=null
            val gallery=s.gallery
            val showDock = s.accountId != null && !showDetail && gallery == null &&
                s.page in setOf(UiPage.NOTES, UiPage.DRAFTS, UiPage.SETTINGS)
            val dockBackdrop = if (showDock) rememberGlassBackdrop() else null
            val dockHeight = maxOf(DockButtonSize, 32.dp + with(LocalDensity.current) { 14.sp.toDp() })
            val dockClearance = if (showDock) dockHeight + DockBottomInset + EdgeFadeBand + 8.dp else 0.dp
            var templatesOpen by remember {mutableStateOf(false)}
            BackHandler(templatesOpen||s.editor!=null||s.preparingMemo!=null||s.page==UiPage.SEARCH||s.page==UiPage.ARCHIVE||s.page==UiPage.ACCOUNTS||s.page==UiPage.SYNC||s.page==UiPage.TEMPLATES||s.page==UiPage.AI_SETTINGS||(s.page==UiPage.LOGIN&&vm.canLeaveLogin)) {
                if(templatesOpen)templatesOpen=false
                else if(imeVisible)keyboard?.hide() else vm.back()
            }
            val audio by vm.audio.state.collectAsStateWithLifecycle()
            val showGallery:(List<MediaDisplay>,Int)->Unit=vm::showGallery
            Column(
                Modifier.fillMaxSize().then(dockBackdrop?.source() ?: Modifier)
                    .memaoAtmosphere().safeDrawingPadding(),
            ) {
                if(s.page==UiPage.LOGIN) {
                    LoginPage(s,onConnect,if(vm.canLeaveLogin)({vm.back()})else null,Modifier.weight(1f),
                        onPasswordConnect,onMethodChange={vm.loginError(null)})
                } else if(s.page==UiPage.ACCOUNTS&&s.editor==null) {
                    AccountsPage(vm,Modifier.weight(1f))
                } else if(s.page==UiPage.SETTINGS&&s.editor==null) {
                    SettingsPage(vm,Modifier.weight(1f), bottomClearance = dockClearance)
                } else if(s.page==UiPage.SYNC&&s.editor==null) {
                    SyncPage(vm,Modifier.weight(1f))
                } else if(s.page==UiPage.TEMPLATES&&s.editor==null) {
                    TemplatesPage(vm,Modifier.weight(1f))
                } else if(s.page==UiPage.AI_SETTINGS&&s.editor==null) {
                    AiSettingsPage(vm,Modifier.weight(1f))
                } else {
                    AdaptivePanes(
                        showDetail=showDetail,
                        modifier=Modifier.weight(1f).fillMaxWidth(),
                        feed={
                            when(s.page) {
                                UiPage.DRAFTS->DraftsPage(vm,vm.drafts,false,bottomClearance=dockClearance)
                                UiPage.ARCHIVE->ArchivePage(vm,vm.archive,audio,showGallery,false)
                                UiPage.SEARCH->SearchPage(vm,vm.search,audio,showGallery,false)
                                else->NotesPage(vm,vm.notes,audio,showGallery,false,bottomClearance=dockClearance)
                            }
                        },
                        detail={EditorPage(vm,audio,showGallery)},
                    )
                }
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding().testTag("navigationShell")) {
                if (dockBackdrop != null) {
                    PhoneDock(
                        s, vm, dockHeight, dockBackdrop, {templatesOpen=true},
                        Modifier.align(Alignment.BottomCenter).padding(
                            start = TabHorizontalInset, end = TabHorizontalInset, bottom = DockBottomInset,
                        ),
                    )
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
private fun AdaptivePanes(showDetail:Boolean,modifier:Modifier=Modifier,feed:@Composable ()->Unit,detail:@Composable ()->Unit) {
    Layout(
        content={
            Box(Modifier.fillMaxSize()){feed()}
            Box(Modifier.fillMaxSize()){detail()}
        },
        modifier=modifier,
    ) {children,constraints->
        val width=constraints.maxWidth
        val height=constraints.maxHeight
        val active=children[if(showDetail)1 else 0].measure(Constraints.fixed(width,height))
        layout(width,height) {active.placeRelative(0,0)}
    }
}

@Composable
private fun PhoneDock(s: MemaoUiState, vm: MemaoViewModel, height: Dp, backdrop: GlassBackdrop, onTemplates: () -> Unit, modifier: Modifier = Modifier) {
    val colors=LocalMemaoColors.current
    val enabled=s.accountId!=null&&!s.sending&&!s.importing
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.weight(1f).height(height)
                .memaoDockGlass(MmCorner.circle, backdrop).padding(3.dp),
        ) {
            DockDestination("笔记", MmIcon.NOTES, "navNotes", s.page == UiPage.NOTES) { vm.navigate(UiPage.NOTES) }
            DockDestination("草稿", MmIcon.DRAFT, "navDrafts", s.page == UiPage.DRAFTS) { vm.navigate(UiPage.DRAFTS) }
            DockDestination("设置", MmIcon.SETTINGS, "navSettings", s.page == UiPage.SETTINGS) { vm.navigate(UiPage.SETTINGS) }
        }
        Box(
            Modifier.size(DockButtonSize).alpha(if(enabled)1f else .4f)
                .memaoFloatingAction(MmCorner.circle)
                .combinedClickable(enabled=enabled,role=Role.Button,onClick=vm::newDraft,onLongClick=onTemplates)
                .testTag("newMemo").semantics {contentDescription="记录";onLongClick(label="从模板创建"){onTemplates();true}},
            contentAlignment=Alignment.Center,
        ) {
            LineIcon(MmIcon.PLUS,tint=colors.action.content)
        }
    }
}

@Composable
private fun RowScope.DockDestination(label: String, icon: MmIcon, tag: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalMemaoColors.current
    val tint = if (selected) colors.action.selectedContent else colors.secondary
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(MmCorner.circle)
            .then(if (selected) Modifier.background(colors.action.selected) else Modifier)
            .clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected }.testTag(tag)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        LineIcon(icon, Modifier.size(20.dp), tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp), maxLines = 1)
    }
}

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
