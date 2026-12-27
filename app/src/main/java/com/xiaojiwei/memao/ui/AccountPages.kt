package com.xiaojiwei.memao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.model.Account
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import kotlinx.coroutines.flow.first
import java.net.URI

@Composable
fun LoginPage(
    s:MemaoUiState,
    onConnect:(String,String)->Unit,
    onBack:(()->Unit)?,
    modifier:Modifier=Modifier,
    onPasswordConnect:((String,String,String)->Unit)?=null,
    onMethodChange:()->Unit={},
) {
    val c=LocalMemaoColors.current
    val keyboard=LocalSoftwareKeyboardController.current
    val editing=s.pendingAuthentication
    var server by remember(editing?.id){mutableStateOf(editing?.serverUrl?:"")}
    var token by remember(editing?.id){mutableStateOf("")}
    var username by remember(editing?.id){mutableStateOf(editing?.username.orEmpty())}
    var password by remember(editing?.id){mutableStateOf("")}
    var passwordLogin by remember(editing?.id){mutableStateOf(editing?.passwordLogin==true)}
    var visible by remember {mutableStateOf(false)}
    var serverError by remember {mutableStateOf<String?>(null)}
    var usernameError by remember {mutableStateOf<String?>(null)}
    var credentialError by remember {mutableStateOf<String?>(null)}
    val savedTokenAvailable=editing!=null&&!editing.passwordLogin&&!editing.needsAuthentication
    val savedSessionAvailable=editing!=null&&editing.passwordLogin&&!editing.needsAuthentication&&
        editing.username.isNotBlank()&&username.trim()==editing.username
    val serverChanged=editing!=null&&server.trim().trimEnd('/')!=editing.serverUrl
    val credentialLabel=if(passwordLogin)"密码" else "访问令牌"
    val managed = onBack != null
    val title = when {
        editing?.needsAuthentication == true -> if (editing.passwordLogin) "重新登录" else "更新令牌"
        editing != null -> "编辑账号"
        else -> "连接服务器"
    }
    Column(modifier.fillMaxWidth().imePadding()) {
        if (managed) MmTopBar(title, onBack, compact = true)
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .padding(top = if (managed) 8.dp else 0.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = TabHorizontalInset, vertical = if (managed) 0.dp else 32.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!managed) {
                    Text("m.",color=c.ink,fontSize=40.sp,fontWeight=FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Text("连接你的 Memos",color=c.ink,style=MaterialTheme.typography.headlineLarge.copy(fontSize=30.sp,fontWeight=FontWeight.SemiBold))
                }
                if(onPasswordConnect!=null) {
                    SettingsOptions(
                        passwordLogin,
                        { method ->
                            if (passwordLogin != method) {
                                passwordLogin = method
                                visible = false
                                credentialError = null
                                usernameError = null
                                serverError = null
                                onMethodChange()
                            }
                        },
                        "accountAuthMethod",
                        listOf(Triple(false, "访问令牌", "tokenLogin"), Triple(true, "用户名和密码", "passwordLogin")),
                        enabled = !s.busy,
                    )
                }
                SettingsPanel {
                    MmField(server,{server=it;serverError=null},
                        "服务器地址",placeholder="https://memos.example.com",error=serverError,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri),inputTag="server",enabled=!s.busy)
                    if(passwordLogin) {
                        MmField(username,{username=it;usernameError=null},"用户名",error=usernameError,
                            keyboardOptions=KeyboardOptions(autoCorrectEnabled=false),inputTag="username",enabled=!s.busy)
                    }
                    MmField(if(passwordLogin)password else token,{
                        if(passwordLogin)password=it else token=it
                        credentialError=null
                    },if(passwordLogin)"密码" else "访问令牌 Token",
                        placeholder=when {
                            passwordLogin&&savedSessionAvailable->"留空则使用已保存的登录会话"
                            passwordLogin->""
                            savedTokenAvailable->"留空则使用已保存的令牌"
                            else->"粘贴 Memos 访问令牌"
                        },error=credentialError,
                        visualTransformation=if(visible)VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                        inputTag=if(passwordLogin)"password" else "token",enabled=!s.busy,
                        trailing={MmIconButton(if(visible)MmIcon.EYE_OFF else MmIcon.EYE,
                            (if(visible)"隐藏" else "显示")+credentialLabel){visible=!visible}})
                    s.loginError?.let {Text(it,color=c.danger,style=MaterialTheme.typography.bodySmall)}
                    SettingsOutlineButton(when {
                        s.busy->"正在验证连接…"
                        editing!=null&&!editing.needsAuthentication->"保存"
                        passwordLogin->"登录"
                        editing!=null->"保存"
                        else->"连接服务器"
                    },{
                        val address=server.trim()
                        val parsed=runCatching {URI(address)}.getOrNull()
                        serverError=when {
                            parsed==null||parsed.scheme !in listOf("http","https")||parsed.host.isNullOrBlank()->"请输入有效的 HTTP 或 HTTPS 服务器地址。"
                            parsed.userInfo!=null||parsed.query!=null||parsed.fragment!=null->"服务器地址不应包含账号、查询参数或片段。"
                            !parsed.path.isNullOrBlank()&&parsed.path!="/"->"首版支持部署在域名根路径的 Memos。"
                            else->null
                        }
                        usernameError=if(passwordLogin&&username.isBlank())"请填写用户名。" else null
                        credentialError=when {
                            passwordLogin&&!savedSessionAvailable&&password.isEmpty()->"请填写密码。"
                            !passwordLogin&&!savedTokenAvailable&&token.isBlank()->"请填写访问令牌。"
                            else->null
                        }
                        if(serverError==null&&usernameError==null&&credentialError==null) {
                            keyboard?.hide()
                            if(passwordLogin)onPasswordConnect?.invoke(address,username.trim(),password)
                            else onConnect(address,token.trim())
                        }
                    },Modifier.fillMaxWidth().testTag("connect"),primary=true,
                        enabled=!s.busy&&when {
                            editing==null->true
                            passwordLogin->!savedSessionAvailable||serverChanged||password.isNotEmpty()
                            else->serverChanged||token.isNotBlank()
                        })
                    if (!managed) Text("需要 Memos 26.11.3 · 支持 HTTP 和 HTTPS", color = c.secondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!managed) {
            Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                LineIcon(MmIcon.LOCK, tint = c.secondary)
                Spacer(Modifier.width(8.dp))
                Text("账号和草稿保存在这台设备", color = c.secondary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun AccountsPage(vm:MemaoViewModel,modifier:Modifier=Modifier) {
    val s=vm.state;val c=LocalMemaoColors.current
    var deleting by remember {mutableStateOf<Account?>(null)}
    var deleteDraftCount by remember {mutableStateOf<Int?>(null)}
    LaunchedEffect(deleting?.id) {deleting?.let {deleteDraftCount=vm.repository.observeDrafts(it.id).first().size}}
    FloatingTopLayout(modifier.fillMaxSize(), topBar = {
        MmTopBar("服务器账号", vm::back, compact = true) {
            if (s.accounts.isNotEmpty()) MmGlassIcon(MmIcon.PLUS, "添加服务器账号", size = TabBarControlHeight) { vm.showLogin() }
        }
    }) { topInset ->
        SettingsDetailContent(topInset) {
            s.error?.let { Text(it, color = c.danger, style = MaterialTheme.typography.bodySmall) }
            if (s.accounts.isEmpty()) {
                SettingsPanel {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("暂无服务器账号", color = c.ink, style = MaterialTheme.typography.titleMedium)
                        SettingsOutlineButton("添加服务器账号", { vm.showLogin() }, primary = true)
                    }
                }
            }
            s.accounts.forEach { account ->
                Column(
                    Modifier.fillMaxWidth().memaoGlass(MmCorner.card, content = true).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(40.dp).background(c.action.selected, MmCorner.circle), contentAlignment = Alignment.Center) {
                            Text(account.displayName.take(1), color = c.action.selectedContent)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(account.displayName, color = c.ink, style = MaterialTheme.typography.titleMedium)
                            Text(account.serverUrl, color = c.secondary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (account.id == s.accountId) {
                            Box(Modifier.background(c.action.selected, MmCorner.circle).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                Text("当前账号", color = c.action.selectedContent, fontSize = 11.sp)
                            }
                        }
                    }
                    if (account.needsAuthentication) {
                        Text(
                            if (account.passwordLogin) "登录会话已失效，本机缓存和草稿仍可使用。" else "访问令牌已失效，本机缓存和草稿仍可使用。",
                            color = c.danger, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (account.id != s.accountId) SettingsOutlineButton("切换", { vm.selectAccount(account) }, Modifier.testTag("account:${account.id}"))
                        val action = when {
                            !account.needsAuthentication -> "编辑"
                            account.passwordLogin -> "重新登录"
                            else -> "更新令牌"
                        }
                        SettingsOutlineButton(action, { vm.showLogin(account) })
                        SettingsOutlineButton("删除", { deleteDraftCount = null; deleting = account }, danger = true)
                    }
                }
            }
        }
    }
    deleting?.let { account ->
        MmDialog(
            title = "删除本地账号？",
            message = "将清理这个账号在本机的数据，包括登录凭据、缓存、${deleteDraftCount?.let { "$it 份" } ?: "所有"}未发送草稿及其图片、音频附件。不影响服务端账号、笔记或其他账号的数据。",
            onDismiss = { deleting = null },
            confirmLabel = "删除账号",
            danger = true,
            confirmEnabled = deleteDraftCount != null,
            onConfirm = { deleting = null; vm.removeAccount(account) },
        ) {
            AccountSummaryCard(account)
        }
    }
}

@Composable
private fun AccountSummaryCard(account: Account) {
    val c = LocalMemaoColors.current
    Row(
        Modifier.fillMaxWidth()
            .clip(MmCorner.widget)
            .background(c.soft)
            .border(1.dp, c.divider, MmCorner.widget)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).background(c.action.selected, MmCorner.circle),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                account.displayName.take(1).uppercase(),
                color = c.action.selectedContent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                account.displayName,
                color = c.ink,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                account.serverUrl,
                color = c.secondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
