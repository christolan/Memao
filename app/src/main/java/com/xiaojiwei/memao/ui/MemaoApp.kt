package com.xiaojiwei.memao.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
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
import com.xiaojiwei.memao.ui.theme.MemaoTheme
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun MemaoApp(vm:MemaoViewModel,onPasswordConnect:((String,String,String)->Unit)?=null,onConnect:(String,String)->Unit) {
    val s=vm.state
    val dark=when(s.settings.theme){ThemeMode.SYSTEM->androidx.compose.foundation.isSystemInDarkTheme();ThemeMode.DARK->true;ThemeMode.LIGHT->false}
    val view=LocalView.current
    SideEffect {
        activityOf(view.context)?.window?.let {window->
            WindowCompat.getInsetsController(window,view).apply {
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
    }
    MemaoTheme(dark) {
        val owner=LocalLifecycleOwner.current
        DisposableEffect(owner,vm) {
            owner.lifecycle.addObserver(vm.audio)
            val observer=LifecycleEventObserver {_,event->if(event==Lifecycle.Event.ON_STOP)vm.flushOnStop()}
            owner.lifecycle.addObserver(observer)
            onDispose {owner.lifecycle.removeObserver(vm.audio);owner.lifecycle.removeObserver(observer)}
        }
        val keyboard=LocalSoftwareKeyboardController.current
        val imeVisible=WindowInsets.isImeVisible
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            val showDetail=s.editor!=null||s.paneOpen
            val gallery=s.gallery
            val showDock=s.accountId!=null&&!showDetail&&gallery==null&&s.page in setOf(UiPage.NOTES,UiPage.DRAFTS,UiPage.ARCHIVE,UiPage.SETTINGS)
            BackHandler(s.editor!=null||s.paneOpen||s.preparingMemo!=null||s.page==UiPage.SEARCH||s.page==UiPage.ACCOUNTS||s.page==UiPage.SYNC||(s.page==UiPage.LOGIN&&s.accountId!=null)) {
                if(imeVisible)keyboard?.hide() else vm.back()
            }
            val audio by vm.audio.state.collectAsStateWithLifecycle()
            val showGallery:(List<MediaDisplay>,Int)->Unit=vm::showGallery
            Box(Modifier.fillMaxSize().testTag("navigationShell")) {
                Atmosphere()
                CompositionLocalProvider(LocalBottomChrome provides if(showDock)104.dp else 0.dp) {
                    Column(Modifier.fillMaxSize()) {
                        if(s.page==UiPage.LOGIN) {
                            LoginPage(s,onConnect,if(s.accountId!=null)({vm.back()})else null,Modifier.weight(1f),
                                onPasswordConnect,onMethodChange={vm.loginError(null)})
                        } else if(s.page==UiPage.ACCOUNTS&&s.editor==null) {
                            AccountsPage(vm,Modifier.weight(1f))
                        } else if(s.page==UiPage.SETTINGS&&s.editor==null) {
                            SettingsPage(vm,Modifier.weight(1f))
                        } else if(s.page==UiPage.SYNC&&s.editor==null) {
                            SyncPage(vm,Modifier.weight(1f))
                        } else {
                            AdaptivePanes(
                                showDetail=showDetail,
                                modifier=Modifier.weight(1f).fillMaxWidth(),
                                feed={
                                    when(s.page) {
                                        UiPage.DRAFTS->DraftsPage(vm,vm.drafts,false)
                                        UiPage.ARCHIVE->ArchivePage(vm,vm.archive,audio,showGallery,false)
                                        UiPage.SEARCH->SearchPage(vm,vm.search,audio,showGallery,false)
                                        else->NotesPage(vm,vm.notes,audio,showGallery,false)
                                    }
                                },
                                detail={DetailPane(vm,audio,showGallery,true)},
                            )
                        }
                    }
                }
                if(showDock) PhoneDock(s,vm,Modifier.align(Alignment.BottomCenter).padding(start=16.dp,end=16.dp,bottom=10.dp))
                s.message?.let {message ->
                    if (s.page != UiPage.NOTES || showDetail) {
                        MessageNotice(message, vm::dismissMessage, Modifier.align(Alignment.BottomCenter).padding(bottom = if(showDock) 96.dp else 12.dp))
                    }
                    LaunchedEffect(message){kotlinx.coroutines.delay(4500);vm.dismissMessage()}
                }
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
private fun PhoneDock(s:MemaoUiState,vm:MemaoViewModel,modifier:Modifier=Modifier) {
    val colors=LocalMemaoColors.current
    val enabled=s.accountId!=null&&!s.sending&&!s.importing
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(Modifier.weight(1f).heightIn(min=64.dp).memaoGlass(RoundedCornerShape(32.dp)).padding(6.dp)) {
            listOf(UiPage.NOTES,UiPage.DRAFTS,UiPage.ARCHIVE,UiPage.SETTINGS).forEach {page->
                val selected=if(page==UiPage.SETTINGS) s.page==UiPage.SETTINGS||s.page==UiPage.ACCOUNTS||s.page==UiPage.SYNC else s.page==page
                DockDestination(page,selected) {vm.navigate(page)}
            }
        }
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(colors.strong).alpha(if(enabled)1f else .4f)
                .clickable(enabled=enabled,role=Role.Button,onClick=vm::newDraft)
                .testTag("newMemo").semantics {contentDescription="记录"},
            contentAlignment=Alignment.Center,
        ) {
            LineIcon(MmIcon.PLUS,tint=colors.onStrong)
        }
    }
}

@Composable
private fun RowScope.DockDestination(page:UiPage,selected:Boolean,onClick:()->Unit) {
    val colors=LocalMemaoColors.current
    val icon=when(page){UiPage.DRAFTS->MmIcon.DRAFT;UiPage.ARCHIVE->MmIcon.ARCHIVE;UiPage.SETTINGS->MmIcon.SETTINGS;else->MmIcon.NOTES}
    val tag=when(page){UiPage.NOTES->"navNotes";UiPage.DRAFTS->"navDrafts";UiPage.ARCHIVE->"navArchive";else->"navSettings"}
    Column(
        Modifier.weight(1f).heightIn(min=52.dp).clip(RoundedCornerShape(26.dp))
            .then(if(selected)Modifier.background(colors.background.copy(alpha=.82f)) else Modifier)
            .clickable(role=Role.Tab,onClick=onClick).semantics {this.selected=selected}.testTag(tag),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center,
    ) {
        LineIcon(icon,Modifier.size(22.dp),tint=if(selected)colors.ink else colors.secondary)
        Text(page.title,color=if(selected)colors.ink else colors.secondary,fontSize=10.sp,maxLines=1)
    }
}

private tailrec fun activityOf(context:Context):Activity?=when(context) {
    is Activity->context
    is ContextWrapper->activityOf(context.baseContext)
    else->null
}

@Composable
internal fun MessageNotice(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalMemaoColors.current
    Row(
        modifier.padding(horizontal = 20.dp, vertical = 20.dp).clip(RoundedCornerShape(8.dp))
            .background(c.soft).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f), color = c.ink, style = MaterialTheme.typography.bodySmall)
        MmIconButton(MmIcon.CLOSE, "关闭提示", onClick = onDismiss)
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
