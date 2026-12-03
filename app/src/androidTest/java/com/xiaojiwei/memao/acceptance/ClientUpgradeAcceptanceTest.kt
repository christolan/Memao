package com.xiaojiwei.memao.acceptance

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xiaojiwei.memao.data.local.MemaoDatabase
import com.xiaojiwei.memao.data.local.TokenVault
import com.xiaojiwei.memao.data.remote.MemosProtocol
import com.xiaojiwei.memao.data.remote.OkHttpMemosGateway
import com.xiaojiwei.memao.domain.MemaoRepository
import com.xiaojiwei.memao.domain.REVIEW_DELETE
import com.xiaojiwei.memao.model.CreateMemo
import com.xiaojiwei.memao.model.MEMOS_VERSION
import com.xiaojiwei.memao.model.newUid
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClientUpgradeAcceptanceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val directory get() = File(context.filesDir, "upgrade-acceptance")
    private val marker get() = File(directory, "fixture.json")
    private val blobSample = byteArrayOf(2, 5, 7, 11, 13)

    @Test fun seedBeforeUpgrade() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("memaoUpgrade") == "true")
        val credentials = JSONObject(File(context.filesDir, "upgrade-credentials.json").readText())
        val server = MemosProtocol.serverOrigin(credentials.getString("serverUrl"))
        check(server.host == "127.0.0.1" || server.host == "localhost")
        val vault = TokenVault(context, "upgrade-credentials")
        val gateway = OkHttpMemosGateway(vault::get)
        val repository = open(vault, gateway)
        try {
            val account = repository.connect(server.toString(), credentials.getString("token"))
            assertEquals("0.31.0", account.version)
            val remote = gateway.create(account, CreateMemo(newUid(), "Keep this deletion pending", emptyList()))
            repository.openMemo(account.id, remote.name)
            repository.changeNote(account.id, remote.name, null)

            val saved = repository.saveDraft(repository.newDraft(account.id).copy(content = "Queued before upgrade"))
            val queued = repository.saveNote(account.id, saved.id)
            val draft = repository.saveDraft(repository.newDraft(account.id).copy(content = "Draft before upgrade"))
            val source = File(context.cacheDir, "upgrade.png").apply { writeBytes(blobSample) }
            try {
                repository.importAttachment(account.id, draft.id, Uri.fromFile(source))
            } finally {
                source.delete()
            }
            marker.writeText(JSONObject().put("account", account.id).put("credential", account.credentialKey)
                .put("queued", queued.name).put("delete", remote.name).put("draft", draft.id).toString())
        } finally {
            repository.close()
        }
    }

    @Test fun verifiesDataAndSyncAfterUpgrade() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("memaoUpgrade") == "true")
        val seeded = JSONObject(marker.readText())
        val vault = TokenVault(context, "upgrade-credentials")
        val gateway = OkHttpMemosGateway(vault::get)
        val repository = open(vault, gateway)
        try {
            val id = seeded.getString("account")
            assertEquals(id, repository.activeAccountId.first())
            val old = repository.accounts.first { it.isNotEmpty() }.single()
            assertEquals(seeded.getString("credential"), old.credentialKey)
            val local = repository.getDraft(id, seeded.getString("draft"))
            assertEquals("Draft before upgrade", local.content)
            assertArrayEquals(blobSample, File(local.attachments.single().localPath).readBytes())
            val oldQueue = repository.syncOperations(id).first()
            val deletion = oldQueue.single { it.memoName == seeded.getString("delete") }
            assertEquals(REVIEW_DELETE, deletion.status)
            assertTrue(oldQueue.any { it.memoName == seeded.getString("queued") })

            assertFalse(repository.synchronize(retry = true))
            val account = repository.accounts.first { it.singleOrNull()?.version == MEMOS_VERSION }.single()
            assertEquals(id, account.id)
            assertEquals(old.credentialKey, account.credentialKey)
            assertEquals("Queued before upgrade", gateway.get(account, seeded.getString("queued")).content)
            assertEquals("Keep this deletion pending", gateway.get(account, deletion.memoName).content)
            assertEquals(REVIEW_DELETE, repository.syncOperations(id).first().single().status)
            repository.undoDelete(id, deletion.id)
            assertTrue(repository.syncOperations(id).first().isEmpty())
            assertEquals("Keep this deletion pending", repository.openMemo(id, deletion.memoName).content)
        } finally {
            repository.close()
        }
    }

    private fun open(vault: TokenVault, gateway: OkHttpMemosGateway): MemaoRepository {
        directory.mkdirs()
        val db = Room.databaseBuilder(context, MemaoDatabase::class.java, "upgrade-acceptance.db").build()
        return MemaoRepository(context, gateway, vault, db, "upgrade-acceptance", directory)
    }
}
