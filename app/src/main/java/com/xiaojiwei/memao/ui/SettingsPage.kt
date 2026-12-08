package com.xiaojiwei.memao.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.xiaojiwei.memao.R
import com.xiaojiwei.memao.model.ThemeMode
import com.xiaojiwei.memao.model.ThemePalette
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.update.UpdateState

@Composable
fun SettingsPage(vm:MemaoViewModel,modifier:Modifier=Modifier) {
    LaunchedEffect(Unit) {vm.loadCache()}
    val updater = vm.appUpdate
    val state by updater.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        updater.onPermissionResult()
    }
    val confirmation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    val pendingConfirmation = state as? UpdateState.Confirm
    LaunchedEffect(pendingConfirmation, lifecycle) {
        if (pendingConfirmation != null && lifecycle == Lifecycle.State.RESUMED) {
            updater.confirm(confirmation::launch)
        }
    }
    SettingsContent(vm.state,vm::setTheme,vm::setPalette,{vm.navigate(UiPage.ACCOUNTS)},vm::loadCache,vm::clearCache,modifier,onArchive={vm.navigate(UiPage.ARCHIVE)},sync={SyncSettingsEntry(vm)}) {
        SettingsUpdate(
            installedVersion = updater.installedVersionName,
            state = state,
            onCheck = updater::check,
            onDownload = updater::download,
            onCancelDownload = updater::cancelDownload,
            onInstall = {
                updater.install {
                    permission.launch(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null)),
                    )
                }
            },
            onConfirm = { updater.confirm(confirmation::launch) },
        )
    }
}

/** The settings surface is independent of I/O so loading, failures and layout can be verified. */
@Composable
fun SettingsContent(
    s:MemaoUiState,
    onTheme:(ThemeMode)->Unit,
    onPalette:(ThemePalette)->Unit,
    onAccounts:()->Unit,
    onLoadCache:()->Unit,
    onClearCache:()->Unit,
    modifier:Modifier=Modifier,
    onArchive: (() -> Unit)? = null,
    sync:@Composable ()->Unit={},
    appUpdate:@Composable ()->Unit={},
) {
    val c=LocalMemaoColors.current
    FloatingTopLayout(modifier.fillMaxSize(), topBar = { MmTopBar("设置") }) { topInset ->
        Box(Modifier.fillMaxSize().padding(top = topInset + 8.dp).verticalScroll(rememberScrollState()),contentAlignment=Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().testTag("settingsBody")
                    .padding(start = TabHorizontalInset, end = TabHorizontalInset, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsHeading("外观")
                SettingsOptions(
                    s.settings.theme, onTheme, "settingsThemeMode",
                    listOf(
                        Triple(ThemeMode.SYSTEM, "跟随系统", "themeSystem"),
                        Triple(ThemeMode.LIGHT, "浅色", "themeLight"),
                        Triple(ThemeMode.DARK, "深色", "themeDark"),
                    ),
                )
                SettingsHeading("主题", Modifier.padding(top = 6.dp))
                SettingsOptions(
                    s.settings.palette, onPalette, "settingsThemePalette",
                    listOf(
                        Triple(ThemePalette.DEFAULT, "默认", "themeDefault"),
                        Triple(ThemePalette.SPRING, "春", "themeSpring"),
                        Triple(ThemePalette.AUTUMN, "秋", "themeAutumn"),
                    ),
                )

                if (onArchive != null) {
                    SettingsHeading("归档", Modifier.padding(top = 6.dp))
                    SettingsGroup {
                        SettingsLinkRow("已归档的笔记", "", "settingsArchive", onArchive)
                    }
                }

                SettingsHeading("服务器", Modifier.padding(top = 6.dp))
                SettingsGroup {
                    SettingsLinkRow("管理账号", s.account?.displayName.orEmpty(), "settingsAccounts", onAccounts)
                    sync()
                }

                SettingsHeading("本机存储", Modifier.padding(top = 6.dp))
                SettingsGroup {
                    val missingValue = if (s.cacheReadError != null) "—" else "读取中…"
                    SettingsStorageValue("普通缓存", s.cache?.ordinaryBytes?.let(::formatSettingsBytes) ?: missingValue, "settingsOrdinaryValue")
                    SettingsStorageValue("受保护的草稿及附件", s.cache?.protectedBytes?.let(::formatSettingsBytes) ?: missingValue, "settingsProtectedValue")

                    s.cacheReadError?.let { error ->
                        SettingsError(error, "settingsReadError")
                        SettingsOutlineButton("重试读取", onLoadCache, Modifier.testTag("cacheReadRetry"), enabled = !s.cacheLoading && !s.cacheClearing, icon = MmIcon.REFRESH)
                    }
                    val hasCache = (s.cache?.ordinaryBytes ?: 0) > 0
                    val clearLabel = when {
                        s.cacheClearing -> "正在清理…"
                        s.cacheLoading && s.cache != null -> "正在更新缓存占用…"
                        s.cacheClearError != null -> "重试清理"
                        s.cache != null && !hasCache -> "暂无可清理缓存"
                        else -> "清理普通缓存"
                    }
                    val clearEnabled = !s.cacheLoading && !s.cacheClearing && s.cacheReadError == null && hasCache
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("clearCache")
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = clearEnabled, role = Role.Button, onClick = onClearCache)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(clearLabel, color = if (clearEnabled) c.ink else c.secondary, fontSize = 16.sp)
                    }
                    SettingsSupportingText("保留所有未发送草稿及其图片、音频。", Modifier.padding(horizontal = 12.dp))
                    s.cacheClearError?.let { SettingsError(it, "settingsClearError") }
                }

                Column(
                    Modifier.fillMaxWidth().memaoGlass(RoundedCornerShape(28.dp), content = true)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Text("Memao", color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    SettingsSupportingText("记录生活里的小事")
                    appUpdate()
                }
            }
        }
    }
}

@Composable
internal fun SettingsUpdate(
    installedVersion: String,
    state: UpdateState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalMemaoColors.current
    val status = when (state) {
        UpdateState.Unchecked -> null
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.Current -> stringResource(R.string.update_current)
        UpdateState.CheckFailed -> stringResource(R.string.update_check_failed)
        is UpdateState.Available -> state.error?.let { stringResource(it) }
            ?: stringResource(R.string.update_available, state.release.versionName)
        is UpdateState.Downloading -> stringResource(R.string.update_downloading, state.percent)
        is UpdateState.Ready -> state.message?.let { stringResource(it) }
            ?: stringResource(R.string.update_ready, state.release.versionName)
        is UpdateState.PreparingInstall -> stringResource(R.string.update_preparing_install)
        is UpdateState.Confirm -> stringResource(R.string.update_confirmation)
        is UpdateState.Installing -> stringResource(R.string.update_installing)
        UpdateState.Installed -> stringResource(R.string.update_installed)
    }
    val showError = when (state) {
        UpdateState.CheckFailed -> true
        is UpdateState.Available -> state.error != null
        is UpdateState.Ready -> state.message == R.string.memao_update_install_failed
        else -> false
    }
    val action = when (state) {
        is UpdateState.Available -> if (state.error == null) R.string.update_download else R.string.update_retry_download
        is UpdateState.Downloading -> R.string.update_cancel_download
        is UpdateState.Ready -> if (state.message == R.string.memao_update_install_permission) {
            R.string.update_open_permissions
        } else {
            R.string.update_install
        }
        is UpdateState.Confirm -> R.string.update_confirm
        is UpdateState.PreparingInstall, is UpdateState.Installing, UpdateState.Installed -> R.string.update_install
        UpdateState.CheckFailed -> R.string.update_retry_check
        else -> R.string.update_check
    }
    val onAction = when (state) {
        is UpdateState.Available -> onDownload
        is UpdateState.Downloading -> onCancelDownload
        is UpdateState.Ready -> onInstall
        is UpdateState.Confirm -> onConfirm
        else -> onCheck
    }
    val enabled = when (state) {
        UpdateState.Checking, is UpdateState.PreparingInstall, is UpdateState.Installing, UpdateState.Installed -> false
        else -> true
    }

    Spacer(Modifier.height(12.dp))
    SettingsSupportingText(stringResource(R.string.update_installed_version, installedVersion))
    status?.let {
        Spacer(Modifier.height(8.dp))
        if (showError) {
            SettingsError(it, "appUpdateStatus")
        } else {
            SettingsSupportingText(
                it,
                Modifier.testTag("appUpdateStatus").semantics {
                    if (state !is UpdateState.Downloading) liveRegion = LiveRegionMode.Polite
                },
            )
        }
    }
    if (state is UpdateState.Downloading) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { state.percent / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = colors.strong,
            trackColor = colors.divider,
        )
    }
    Spacer(Modifier.height(12.dp))
    SettingsOutlineButton(
        stringResource(action),
        onAction,
        Modifier.testTag("appUpdateAction"),
        enabled = enabled,
    )
    if (state is UpdateState.Available && state.error != null) {
        Spacer(Modifier.height(8.dp))
        SettingsOutlineButton(
            stringResource(R.string.update_retry_check),
            onCheck,
            Modifier.testTag("appUpdateCheckAgain"),
        )
    }
}

@Composable
private fun <T> SettingsOptions(selected: T, onSelect: (T) -> Unit, groupTag: String, options: List<Triple<T, String, String>>) {
    val style=MaterialTheme.typography.bodyMedium.copy(fontSize=14.sp,lineHeight=22.sp,fontWeight=FontWeight.Medium)
    val measurer=rememberTextMeasurer()
    val density=LocalDensity.current
    val longestLabel=options.maxOf {measurer.measure(AnnotatedString(it.second),style=style,softWrap=false,maxLines=1).size.width}
    val minimumOptionWidth=maxOf(48.dp,with(density){longestLabel.toDp()}+16.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val horizontal=maxWidth>=minimumOptionWidth*options.size+8.dp
        val container=Modifier.fillMaxWidth().testTag(groupTag)
            .selectableGroup().memaoGlass(RoundedCornerShape(24.dp)).padding(horizontal = 4.dp)
        if(horizontal) {
            Row(container) {
                options.forEach { (mode,label,tag) ->
                    SettingsThemeOption(label,tag,selected==mode,true,style,{onSelect(mode)},Modifier.weight(1f))
                }
            }
        } else {
            Column(container,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                options.forEach { (mode,label,tag) ->
                    SettingsThemeOption(label,tag,selected==mode,false,style,{onSelect(mode)},Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun SettingsThemeOption(label:String,tag:String,selected:Boolean,horizontal:Boolean,style:TextStyle,onClick:()->Unit,modifier:Modifier) {
    val c=LocalMemaoColors.current
    val foreground = if (selected) c.action.content else c.secondary
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.heightIn(min = 48.dp).testTag(tag)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(shape)
                .then(if (selected) Modifier.background(c.action.selected).border(1.dp, c.action.floatingEdge, shape) else Modifier)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = if (horizontal) Alignment.Center else Alignment.CenterStart,
        ) {
            Text(label, color = foreground, style = style.copy(fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal))
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().memaoGlass(RoundedCornerShape(28.dp)).padding(8.dp), content = content)
}

@Composable
internal fun SettingsLinkRow(
    label: String,
    value: String,
    tag: String,
    onClick: () -> Unit,
    error: Boolean = false,
) {
    val c = LocalMemaoColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(tag).clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, Modifier.weight(1f), color = c.ink, fontSize = 16.sp)
        if (value.isNotEmpty()) {
            Text(value, Modifier.weight(1f), color = if (error) c.danger else c.secondary,
                fontSize = 14.sp, textAlign = TextAlign.End)
        }
        LineIcon(MmIcon.NEXT, Modifier.size(16.dp), c.secondary)
    }
}

@Composable
private fun SettingsStorageValue(label: String, value: String, tag: String) {
    val c = LocalMemaoColors.current
    val style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 24.sp)
    val valueStyle = style.copy(fontSize = 14.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = with(density) { measurer.measure(AnnotatedString(label), style, softWrap = false).size.width.toDp() }
    val valueWidth = with(density) { measurer.measure(AnnotatedString(value), valueStyle, softWrap = false).size.width.toDp() }
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (maxWidth >= labelWidth + valueWidth + 12.dp) {
            Row(Modifier.fillMaxWidth().align(Alignment.Center), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = c.ink, style = style)
                Text(value, Modifier.testTag(tag), color = c.secondary, style = valueStyle)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, color = c.ink, style = style)
                Text(value, Modifier.align(Alignment.End).testTag(tag), color = c.secondary, style = valueStyle)
            }
        }
    }
}

@Composable
private fun SettingsOutlineButton(label:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,icon:MmIcon?=null) {
    val c=LocalMemaoColors.current
    Row(
        modifier.heightIn(min=48.dp).clip(RoundedCornerShape(8.dp))
            .background(if(enabled)c.background else c.soft)
            .border(1.dp,if(enabled)c.secondary else c.divider,RoundedCornerShape(8.dp))
            .clickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(horizontal=16.dp,vertical=11.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically,
    ) {
        val foreground=if(enabled)c.ink else c.secondary
        if(icon!=null) {LineIcon(icon,Modifier.size(18.dp),foreground);Spacer(Modifier.width(8.dp))}
        Text(label,color=foreground,fontSize=14.sp,lineHeight=22.sp,fontWeight=FontWeight.Medium)
    }
}

@Composable
private fun SettingsHeading(label:String,modifier:Modifier=Modifier) {
    Text(label, modifier.padding(horizontal = 8.dp), color = LocalMemaoColors.current.secondary, fontSize = 13.sp, lineHeight = 16.sp)
}

@Composable
private fun SettingsSupportingText(text:String,modifier:Modifier=Modifier) {
    Text(text,modifier,color=LocalMemaoColors.current.secondary,fontSize=13.sp,lineHeight=21.sp)
}

@Composable
private fun SettingsError(text:String,tag:String) {
    Text(text,Modifier.testTag(tag).semantics {liveRegion=LiveRegionMode.Polite},color=LocalMemaoColors.current.danger,fontSize=13.sp,lineHeight=21.sp)
}

private fun formatSettingsBytes(bytes:Long):String=when {
    bytes>=1024L*1024*1024->"%.2f GB".format(bytes.toDouble()/(1024*1024*1024))
    bytes>=1024L*1024->"%.1f MB".format(bytes.toDouble()/(1024*1024))
    bytes>=1024L->"%.1f KB".format(bytes.toDouble()/1024)
    else->"$bytes B"
}
