package com.xiaojiwei.memao.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.xiaojiwei.memao.data.local.MemaoDatabase
import com.xiaojiwei.memao.data.local.TokenVault
import com.xiaojiwei.memao.data.remote.OkHttpMemosGateway
import com.xiaojiwei.memao.domain.MemaoRepository
import com.xiaojiwei.memao.model.Account
import com.xiaojiwei.memao.model.CreateMemo
import com.xiaojiwei.memao.model.Memo
import com.xiaojiwei.memao.model.MemoPage
import com.xiaojiwei.memao.model.MemoQuery
import com.xiaojiwei.memao.model.UpdateMemo
import com.xiaojiwei.memao.model.newUid
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue

internal class RealTestEnvironment(private val context: Context) {
    private val preferences = "real_" + UUID.randomUUID().toString().replace("-", "")
    private val root = File(context.cacheDir, preferences).apply { mkdirs() }
    private val vault = TokenVault(context, preferences + "_tokens")
    val database = Room.inMemoryDatabaseBuilder(context, MemaoDatabase::class.java).build()
    val gateway = OkHttpMemosGateway(vault::get, replaceRefreshToken = vault::replace)
    val repository = MemaoRepository(context, gateway, vault, database, preferences, root)
    val account: Account
    private val created = linkedSetOf<String>()

    init {
        val arguments = InstrumentationRegistry.getArguments()
        val server = arguments.getString("memaoServer").orEmpty()
        val username = arguments.getString("memaoUsername").orEmpty()
        val password = arguments.getString("memaoPassword").orEmpty()
        assumeTrue(
            "需要真实 test 环境：memaoServer、memaoUsername、memaoPassword",
            server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
        )
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant ${context.packageName} android.permission.ACCESS_LOCAL_NETWORK")
            .close()
        account = runBlocking { repository.connectWithPassword(server, username, password, editingId = null) }
    }

    fun viewModel(store: ViewModelStore): MemaoViewModel = ViewModelProvider(store, object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MemaoViewModel(repository, context, SavedStateHandle()) as T
    })[MemaoViewModel::class.java]

    fun createMemo(content: String): Memo = runBlocking {
        gateway.create(account, CreateMemo(newUid(), content, emptyList())).also { created += it.name }
    }

    fun archiveMemo(name: String): Memo = runBlocking {
        gateway.update(account, UpdateMemo(name, state = "ARCHIVED")).also { created += it.name }
    }

    fun memos(query: MemoQuery = MemoQuery()): MemoPage = runBlocking { gateway.list(account, query) }

    fun cleanup() {
        runBlocking {
            created.forEach { runCatching { gateway.delete(account, it) } }
            repository.close()
        }
        root.deleteRecursively()
        context.deleteSharedPreferences(preferences)
        context.deleteSharedPreferences(preferences + "_tokens")
    }
}
