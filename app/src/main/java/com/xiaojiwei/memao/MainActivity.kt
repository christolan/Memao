package com.xiaojiwei.memao

import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.AbstractSavedStateViewModelFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.xiaojiwei.memao.ui.MemaoApp
import com.xiaojiwei.memao.ui.MemaoViewModel
import com.xiaojiwei.memao.ui.UiPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val factory=object:AbstractSavedStateViewModelFactory(this,savedInstanceState) {
            override fun <T:ViewModel> create(key:String,modelClass:Class<T>,handle:SavedStateHandle):T {
                val repository=(application as MemaoApplication).repository
                @Suppress("UNCHECKED_CAST")
                return MemaoViewModel(repository,applicationContext,handle,ownsRepository=false) as T
            }
        }
        val vm=ViewModelProvider(this,factory)[MemaoViewModel::class.java]
        setContent {
            var pending by remember {mutableStateOf<((Boolean)->Unit)?>(null)}
            var checking by remember {mutableStateOf(false)}
            val scope=rememberCoroutineScope()
            val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {granted ->
                val complete=pending
                pending=null
                complete?.invoke(granted)
            }
            fun connect(server:String,authenticate:()->Unit) {
                if(!checking&&pending==null)scope.launch {
                    checking=true
                    val editing=vm.state.pendingAuthentication
                    fun complete(granted:Boolean) {
                        if(vm.state.page!=UiPage.LOGIN||vm.state.pendingAuthentication!==editing)return
                        if(granted)authenticate()
                        else vm.loginError("未获得局域网访问权限，无法连接局域网服务器。请允许权限后重试；已有缓存和草稿保留。")
                    }
                    try {
                        val needsLocalPermission=Build.VERSION.SDK_INT>=37&&
                            checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK")!=PackageManager.PERMISSION_GRANTED&&
                            withContext(Dispatchers.IO){isLocalServer(server)}
                        if(needsLocalPermission) {
                            pending=::complete
                            permission.launch("android.permission.ACCESS_LOCAL_NETWORK")
                        } else complete(true)
                    } finally {checking=false}
                }
            }
            MemaoApp(vm,onPasswordConnect={server,username,password ->
                connect(server) {vm.connectWithPassword(server,username,password)}
            }) {server,token -> connect(server) {vm.connect(server,token)}}
        }
    }
}

/** DNS is inspected only for the server supplied by the user, never for background discovery. */
private fun isLocalServer(server:String):Boolean {
    val host=runCatching {Uri.parse(server).host}.getOrNull()?:return false
    if(host.equals("localhost",ignoreCase=true)||host.endsWith(".local",ignoreCase=true)||(!host.contains('.')&&!host.contains(':')))return true
    return runCatching {InetAddress.getAllByName(host).any {it.isSiteLocalAddress||it.isLinkLocalAddress||it.isLoopbackAddress}}.getOrDefault(false)
}
