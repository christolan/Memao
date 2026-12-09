package com.xiaojiwei.memao.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaojiwei.memao.data.local.ModelCodec
import com.xiaojiwei.memao.data.local.SyncOperation
import com.xiaojiwei.memao.domain.ARCHIVE
import com.xiaojiwei.memao.domain.CONFLICT
import com.xiaojiwei.memao.domain.DELETE
import com.xiaojiwei.memao.domain.FAILED
import com.xiaojiwei.memao.domain.QUEUED
import com.xiaojiwei.memao.domain.RETRYABLE
import com.xiaojiwei.memao.domain.REVIEW_DELETE
import com.xiaojiwei.memao.domain.SENDING
import com.xiaojiwei.memao.model.ConflictChoice
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun SyncSettingsEntry(vm: MemaoViewModel) {
    val id = vm.state.accountId ?: return
    val operations by remember(id) { vm.repository.syncOperations(id) }.collectAsStateWithLifecycle(emptyList())
    val progress by remember(id) { vm.repository.syncProgress(id) }.collectAsStateWithLifecycle(null)
    val issueCount = operations.count { it.status in setOf(CONFLICT, FAILED, RETRYABLE, REVIEW_DELETE) } + if (progress?.error != null) 1 else 0
    val completedAt = progress?.completedAt ?: 0
    val summary = when {
        vm.state.account?.needsAuthentication == true ->
            if (vm.state.account?.passwordLogin == true) "需要重新登录" else "需要更新访问令牌"
        issueCount > 0 -> "${issueCount} 项需要处理"
        operations.any { it.status == SENDING } -> "正在同步"
        operations.isNotEmpty() -> "${operations.size} 项待同步"
        completedAt > 0 -> "已同步"
        else -> "等待首次同步"
    }
    SettingsLinkRow("同步管理", summary, "settingsSync", { vm.navigate(UiPage.SYNC) }, error = issueCount > 0)
}

@Composable
internal fun SyncPage(vm: MemaoViewModel, modifier: Modifier = Modifier) {
    val account = vm.state.account ?: return
    val operations by remember(account.id) { vm.repository.syncOperations(account.id) }.collectAsStateWithLifecycle(emptyList())
    val progress by remember(account.id) { vm.repository.syncProgress(account.id) }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var selected by remember(account.id) { mutableStateOf<Long?>(null) }
    var deleteReview by remember(account.id) { mutableStateOf<Long?>(null) }
    var error by remember(account.id) { mutableStateOf<String?>(null) }
    var acting by remember(account.id) { mutableStateOf(false) }
    val colors = LocalMemaoColors.current

    fun act(operation: suspend () -> Unit) {
        if (acting) return
        acting = true
        error = null
        scope.launch {
            try {
                operation()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                error = failure.message ?: "操作未完成"
            } finally {
                acting = false
            }
        }
    }

    val conflict = operations.firstOrNull { it.id == selected && it.status == CONFLICT }
    BackHandler(conflict != null) { if (!acting) selected = null }
    if (conflict != null) {
        SyncConflictPage(conflict, acting, error, { selected = null; error = null }, modifier) { choice ->
            act {
                vm.repository.resolveSync(account.id, conflict.id, choice)
                selected = null
            }
        }
        return
    }

    deleteReview?.let { id ->
        MmDialog("确认同步删除？", "这条笔记、关联附件和所有评论及回复都会被删除。",
            onDismiss = { deleteReview = null }, actions = {
                MmButton("取消", { deleteReview = null })
                MmButton("继续删除", {
                    deleteReview = null
                    act { vm.repository.retryOperation(account.id, id, confirmMigratedDelete = true) }
                }, danger = true)
            })
    }

    FloatingTopLayout(modifier.fillMaxSize(), topBar = {
        MmTopBar("同步管理", vm::back, compact = true)
    }) { topInset ->
        SettingsDetailContent(topInset) {
            val groups = listOf(
                "需要处理" to operations.filter { it.status in setOf(FAILED, RETRYABLE, CONFLICT, REVIEW_DELETE) },
                "正在同步" to operations.filter { it.status == SENDING },
                "待同步" to operations.filter { it.status == QUEUED },
            )
            val completedAt = progress?.completedAt ?: 0
            val progressError = progress?.error?.takeUnless { account.needsAuthentication }
            SettingsPanel {
                val title = when {
                    account.needsAuthentication -> if (account.passwordLogin) "登录会话已失效" else "访问令牌已失效"
                    operations.isEmpty() -> "暂无待同步任务"
                    completedAt > 0 -> "上次同步"
                    else -> "等待首次同步"
                }
                Text(title, color = if (account.needsAuthentication) colors.danger else colors.ink, style = MaterialTheme.typography.titleMedium)
                if (account.needsAuthentication) {
                    Text("本机笔记和草稿仍可使用。", color = colors.secondary, style = MaterialTheme.typography.bodySmall)
                    SettingsOutlineButton(
                        if (account.passwordLogin) "重新登录" else "更新令牌",
                        { vm.showLogin(account) }, Modifier.align(Alignment.End), primary = true,
                    )
                } else if (completedAt > 0) {
                    Text(displayTime(completedAt), color = colors.secondary, style = MaterialTheme.typography.bodySmall)
                } else if (operations.isEmpty()) {
                    Text("等待首次同步", color = colors.secondary, style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let { Text(it, color = colors.danger, style = MaterialTheme.typography.bodySmall) }
            if (progressError != null) {
                SettingsPanel {
                    Text("读取服务器变更失败 · $progressError", color = colors.danger, style = MaterialTheme.typography.bodySmall)
                    SettingsOutlineButton("重试读取", vm.repository::requestSync)
                }
            }
            for ((label, items) in groups) {
                if (items.isEmpty()) continue
                SettingsPanel {
                    Text(label, color = colors.ink, style = MaterialTheme.typography.titleMedium)
                    items.forEachIndexed { index, operation ->
                        if (index > 0) MmRule()
                        val actions = buildList<Pair<String, () -> Unit>> {
                            when (operation.status) {
                                REVIEW_DELETE -> add("复核删除" to { deleteReview = operation.id })
                                FAILED, RETRYABLE -> add("重试" to { act { vm.repository.retryOperation(account.id, operation.id) } })
                                CONFLICT -> add("查看版本" to { error = null; selected = operation.id })
                            }
                            if (operation.kind == DELETE && !operation.started && operation.status != CONFLICT) {
                                add("撤销删除" to { act { vm.repository.undoDelete(account.id, operation.id) } })
                            }
                        }
                        SyncTaskRow(operation, actions, enabled = !acting)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncConflictPage(operation: SyncOperation, acting: Boolean, error: String?, back: () -> Unit, modifier: Modifier, apply: (ConflictChoice) -> Unit) {
    val colors = LocalMemaoColors.current
    val local = remember(operation.proposed) { ModelCodec.memo(operation.proposed) }
    val server = remember(operation.remote) { operation.remote?.let(ModelCodec::memo) }
    val deleting = operation.kind == DELETE
    val editing = operation.draft != null
    var choice by remember(operation.id) { mutableStateOf<ConflictChoice?>(null) }
    val options = buildList {
        add(if (deleting) Triple(ConflictChoice.KEEP_SERVER, "取消删除", "恢复笔记并显示服务器版本。")
            else Triple(ConflictChoice.KEEP_SERVER, "采用服务器版本", if (editing) "本机版本留在草稿箱。" else "恢复服务器上的笔记状态。"))
        if (server != null) {
            add(if (deleting) Triple(ConflictChoice.OVERWRITE, "继续删除", "删除服务器版本及其附件、评论和回复。")
                else Triple(ConflictChoice.OVERWRITE, "采用本机版本", "将本机版本同步到原笔记。"))
        }
        if (editing) add(Triple(ConflictChoice.SAVE_AS_NEW, "另存为新笔记", "保留原笔记的服务器版本，并将本机版本另存为私密笔记。"))
    }

    FloatingTopLayout(modifier.fillMaxSize(), topBar = {
        MmTopBar(if (deleting) "删除冲突" else "版本冲突", { if (!acting) back() }, compact = true)
    }) { topInset ->
        SettingsDetailContent(topInset) {
            VersionComparison("服务器版本", server?.updateTime, server?.content ?: "服务器上的笔记已删除。", server?.attachments?.size ?: 0)
            VersionComparison(if (deleting) "本机删除前的版本" else "本机版本", local.updateTime, local.content, local.attachments.size)
            SettingsPanel {
                options.forEachIndexed { index, (option, label, description) ->
                    if (index > 0) MmRule()
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .selectable(selected = choice == option, enabled = !acting, role = Role.RadioButton) { choice = option }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val shape = RoundedCornerShape(12.dp)
                        val indicator = if (choice == option) {
                            Modifier.background(colors.action.selected, shape).border(1.dp, colors.action.floatingEdge, shape)
                        } else Modifier.background(colors.soft, shape)
                        Box(Modifier.size(24.dp).then(indicator), contentAlignment = Alignment.Center) {
                            if (choice == option) LineIcon(MmIcon.CHECK, Modifier.size(16.dp), colors.action.content)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(label, color = colors.ink, style = MaterialTheme.typography.titleMedium)
                            Text(description, color = colors.secondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                error?.let { Text(it, color = colors.danger, style = MaterialTheme.typography.bodySmall) }
            }
            SettingsOutlineButton(
                "确认处理", { choice?.let(apply) }, Modifier.align(Alignment.End), enabled = choice != null && !acting, primary = true,
            )
        }
    }
}

@Composable
private fun SyncTaskRow(operation: SyncOperation, actions: List<Pair<String, () -> Unit>>, enabled: Boolean) {
    val colors = LocalMemaoColors.current
    val memo = ModelCodec.memo(operation.proposed)
    val name = memo.content.lineSequence().firstOrNull { it.isNotBlank() } ?: "附件笔记"
    val status = when (operation.status) {
        FAILED, RETRYABLE -> "同步失败 · ${operation.error ?: "请求失败"}"
        REVIEW_DELETE -> "服务端已升级 · 删除待确认"
        CONFLICT -> if (operation.kind == DELETE) "有冲突 · 删除已暂停" else "有新版本 · 两个版本均已保留"
        SENDING -> "同步中"
        else -> when (operation.kind) {
            DELETE -> "待同步 · 已删除"
            ARCHIVE -> if (memo.archived) "待同步 · 已归档" else "待同步 · 已恢复"
            else -> "等待同步"
        }
    }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 132.dp).weight(1f)) {
            Text(name, color = colors.ink, style = MaterialTheme.typography.bodyMedium)
            Text(status, color = if (operation.status in setOf(FAILED, RETRYABLE, CONFLICT, REVIEW_DELETE)) colors.danger else colors.secondary,
                style = MaterialTheme.typography.bodySmall)
        }
        actions.forEach { (label, action) ->
            SettingsOutlineButton(label, action, enabled = enabled)
        }
    }
}

@Composable
private fun VersionComparison(label:String,time:String?,content:String,count:Int) {
    val c=LocalMemaoColors.current
    SettingsPanel {
        Column {
            Text(label, color = c.ink, style = MaterialTheme.typography.titleMedium)
            val metadata = listOfNotNull(time?.let(::displayTime), "$count 个附件".takeIf { count > 0 })
            if (metadata.isNotEmpty()) Text(metadata.joinToString(" · "), color = c.secondary, style = MaterialTheme.typography.bodySmall)
        }
        if (content.isNotBlank()) Markdown(content, compact = true)
    }
}
