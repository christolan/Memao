package com.xiaojiwei.memao.ui

import android.content.Context
import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xiaojiwei.memao.data.local.MemaoDatabase
import com.xiaojiwei.memao.data.local.TokenVault
import com.xiaojiwei.memao.domain.MemaoRepository
import com.xiaojiwei.memao.model.*
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** These are constrained-window emulator checks, not physical foldable-device acceptance. */
@RunWith(AndroidJUnit4::class)
class AdaptiveDrawerTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val width = mutableStateOf(420.dp)
    private val height = mutableStateOf(760.dp)
    private val fontScale = mutableStateOf(1f)
    private var repository: MemaoRepository? = null
    private var store: ViewModelStore? = null
    private var fixtureFiles: File? = null
    private var preferences: String? = null

    @After fun cleanFixture() {
        compose.runOnUiThread { store?.clear() }
        runBlocking { repository?.close() }
        fixtureFiles?.deleteRecursively()
        preferences?.let { name ->
            val context = ApplicationProvider.getApplicationContext<Context>()
            context.deleteSharedPreferences(name)
            context.deleteSharedPreferences(name + "_tokens")
        }
    }

    @Test fun phoneDockStaysVisibleAndSwitchesPagesWithoutShowingTheAccount() {
        val vm = start()
        compose.onNodeWithTag("navNotes").assertIsDisplayed().assertIsSelected().assertTextEquals("笔记")
        compose.onNodeWithTag("newMemo").assertIsDisplayed().assert(hasContentDescription("记录"))
        compose.onNodeWithText("测试账号").assertDoesNotExist()
        compose.onNodeWithText("归档").assertDoesNotExist()
        saveScreenshot("dock-notes.png")
        compose.onNodeWithTag("navDrafts").performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.DRAFTS }
        compose.onNodeWithTag("navDrafts").assertIsSelected()
        compose.onNodeWithTag("newMemo").assertIsDisplayed()
        compose.onNodeWithTag("navSettings").performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.SETTINGS }
        compose.onNodeWithTag("navSettings").assertIsSelected()
        compose.onNodeWithTag("settingsArchive").performScrollTo().performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.ARCHIVE }
        compose.onNodeWithTag("newMemo").assertDoesNotExist()
        compose.onNodeWithTag("navSettings").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.SETTINGS }
        compose.runOnIdle { width.value = 1000.dp }
        compose.onNodeWithTag("navSettings").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithTag("navigationDrawer").assertDoesNotExist()
        compose.onNodeWithTag("navNotes").performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.NOTES }
    }

    @Test fun leavingTheEditorSavesTheDraft() {
        val gateway = DrawerGateway()
        val vm = start(gateway)
        compose.onNodeWithTag("newMemo").performClick()
        compose.waitUntil(10_000) { vm.state.editor != null }
        compose.onNodeWithTag("newMemo").assertDoesNotExist()
        compose.onNodeWithTag("editorBody").performTextInput("离开编辑后仍保留的内容")
        compose.onNodeWithTag("editorBody").performTextInputSelection(TextRange(2, 5))
        val draftId = compose.runOnIdle { vm.state.editor!!.id }
        pressBackUntil { vm.state.editor == null && !vm.state.saving }
        val saved = runBlocking { vm.repository.getDraft(vm.state.accountId!!, draftId) }
        assertEquals("离开编辑后仍保留的内容", saved.content)
        assertEquals(0, gateway.publishes)
        compose.onNodeWithTag("navNotes").assertIsDisplayed()
    }

    @Test fun wideDarkWindowKeepsThePhoneDockAndCanFilterALongTag() {
        width.value = 1000.dp
        height.value = 430.dp
        fontScale.value = 1.8f
        val longTag = "散步途中看到的风景与随手记录的灵感"
        val vm = start(DrawerGateway(listOf(Memo("memos/longtag", "短句 #$longTag", "users/1", tags = listOf(longTag)))))
        compose.runOnIdle { vm.setTheme(ThemeMode.DARK) }
        compose.waitUntil(10_000) { vm.state.settings.theme == ThemeMode.DARK }
        val dockBounds = compose.onNodeWithTag("newMemo").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("navSettings").assertIsDisplayed()
        assertEquals(dockBounds, compose.onNodeWithTag("newMemo").assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText("测试账号").assertDoesNotExist()
        compose.onNodeWithTag("navSettings").performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.SETTINGS }
        compose.onNodeWithTag("navSettings").assertIsSelected()
        compose.onNodeWithTag("navNotes").performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.NOTES }
        compose.onNodeWithTag("openTagFilter").performClick()
        compose.onNodeWithTag("tagFilterOptions").performScrollToNode(hasTestTag("tag:$longTag"))
        compose.onNodeWithTag("tag:$longTag").assertTextEquals("#$longTag", "1").performClick()
        compose.waitUntil(10_000) { vm.state.tag == longTag }
        compose.onNodeWithTag("pageTitle").assertTextEquals("笔记")
        compose.onNodeWithTag("openTagFilter").assertTextEquals("#$longTag").assertHasClickAction()
        compose.onNodeWithTag("clearTagFilter").assertHasClickAction()
        val tagLayout = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText("#$longTag") and hasAnyAncestor(hasTestTag("openTagFilter")), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(tagLayout) }
        assertEquals(1, tagLayout.single().lineCount)
        val searchBounds = compose.onNodeWithTag("openSearch").fetchSemanticsNode().boundsInRoot
        val clearBounds = compose.onNodeWithTag("clearTagFilter").fetchSemanticsNode().boundsInRoot
        assertTrue(clearBounds.right <= searchBounds.left)
        compose.onNodeWithTag("newMemo").performClick()
        compose.waitUntil(10_000) { vm.state.editor != null }
        compose.onNodeWithTag("newMemo").assertDoesNotExist()
        compose.onNodeWithTag("editorBody").assertExists()
    }

    @Test fun resizingRetainsSearchFilterAndFeedPosition() {
        val matching = (0 until 30).map { index ->
            Memo("memos/drawer$index", "记录 $index\n#日常", "users/1", createTime = "2026-11-06T00:00:00Z", tags = listOf("日常"))
        }
        val otherTag = Memo("memos/travel", "记录旅途 #旅行", "users/1", createTime = "2026-11-06T00:00:00Z", tags = listOf("旅行"))
        val otherKeyword = Memo("memos/walk", "散步 #日常", "users/1", createTime = "2026-11-06T00:00:00Z", tags = listOf("日常"))
        val archived = Memo("memos/archived", "归档正文 #存档", "users/1", state = "ARCHIVED", tags = listOf("存档"))
        val vm = start(DrawerGateway(memos = matching + otherTag + otherKeyword + archived))
        val feedTitle = hasTestTag("pageTitle") and hasAnyAncestor(hasTestTag("feedPage"))
        compose.onNode(feedTitle).assertTextEquals("笔记")
        compose.onNodeWithTag("openSearch").assertIsDisplayed()
        compose.onNodeWithTag("search").assertDoesNotExist()
        val searchBounds = compose.onNodeWithTag("openSearch").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("openTagFilter").performClick()
        compose.onNodeWithTag("tag:日常").assertIsDisplayed().assertTextEquals("#日常", "31")
        compose.onNodeWithTag("tag:all").assertIsSelected()
        compose.onNodeWithTag("tag:日常").performScrollTo().performClick()
        compose.waitUntil(10_000) { vm.state.tag == "日常" && vm.state.memos.map { it.name }.toSet() == (matching + otherKeyword).map { it.name }.toSet() }
        compose.onNodeWithTag("tagFilterSheet").assertDoesNotExist()
        assertEquals(searchBounds, compose.onNodeWithTag("openSearch").fetchSemanticsNode().boundsInRoot)
        compose.onNode(feedTitle).assertTextEquals("笔记").assertIsDisplayed().assertHasNoClickAction()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("memo:memos/drawer0"))
        compose.onNode(hasTestTag("memoLineText") and hasAnyAncestor(hasTestTag("memo:memos/drawer0")), useUnmergedTree = true)
            .assertTextContains("记录 0", substring = true)
            .assertTextContains("#日常", substring = true)
        compose.onNodeWithTag("openTagFilter").assertTextEquals("#日常").assertHasClickAction()
        compose.onNodeWithTag("clearTagFilter").assertHasClickAction()
        val newMemo = compose.onNodeWithTag("newMemo").assertIsDisplayed()
        val dockBounds = newMemo.fetchSemanticsNode().boundsInRoot
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("memo:memos/drawer18"))
        assertEquals(dockBounds, newMemo.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
        val key = compose.runOnIdle { vm.notes.scrollKey }
        val initialIndex = compose.runOnIdle { vm.scroll(key).first }
        assertTrue("Fixture must be scrolled past its header", initialIndex > 1)
        compose.onNode(feedTitle).assertTextEquals("笔记").assertIsDisplayed()
        compose.onNodeWithTag("openSearch").assertIsDisplayed().performClick()
        newMemo.assertDoesNotExist()
        val search = compose.onNodeWithTag("search")
        search.performTextReplacement("记录")
        search.performImeAction()
        compose.waitUntil(10_000) { !vm.search.state.loading && vm.search.state.memos.map { it.name }.toSet() == matching.map { it.name }.toSet() }
        compose.runOnIdle { width.value = 1000.dp }
        compose.onNodeWithTag("search").assertIsDisplayed().assertTextEquals("记录")
        compose.onNodeWithTag("searchResults").assertIsDisplayed()
        compose.onNodeWithTag("cancelSearch").assertIsDisplayed().performClick()
        compose.onNode(feedTitle).assertTextEquals("笔记").assertIsDisplayed()
        compose.onNodeWithTag("navNotes").assertTextEquals("笔记")
        compose.runOnIdle {
            assertEquals("日常", vm.state.tag)
            assertEquals(initialIndex, vm.scroll(key).first)
            width.value = 420.dp
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(initialIndex, vm.scroll(key).first) }
        compose.runOnIdle { width.value = 1000.dp }
        compose.onNodeWithTag("openTagFilter").performClick()
        compose.onNodeWithTag("tag:日常").assertIsSelected()
        compose.onNodeWithTag("tag:all").performScrollTo().performClick()
        compose.waitUntil(10_000) { vm.state.tag == null && vm.state.memos.map { it.name }.toSet() == (matching + otherTag + otherKeyword).map { it.name }.toSet() }
        compose.onNodeWithTag("navNotes").assertIsDisplayed()
        compose.onNodeWithTag("openTagFilter").assertTextEquals("标签")
        compose.onNodeWithTag("clearTagFilter").assertDoesNotExist()
        compose.onNode(feedTitle).assertTextEquals("笔记")
        compose.onNodeWithTag("search").assertDoesNotExist()
        val otherTagIndex = compose.runOnIdle { vm.notes.state.memos.indexOfFirst { it.name == otherTag.name } }
        compose.onNodeWithTag("feedList").performScrollToIndex(otherTagIndex)
        compose.onNode(hasTestTag("memoLineText") and hasAnyAncestor(hasTestTag("memo:${otherTag.name}")), useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("记录旅途", substring = true)
            .assertTextContains("#旅行", substring = true)
        compose.onNodeWithTag("memo:${otherTag.name}").performClick()
        compose.runOnIdle { assertTrue(!vm.state.paneOpen); assertEquals(null, vm.state.editor) }
        compose.onNode(feedTitle).assertTextEquals("笔记")
        compose.onAllNodes(hasText("#旅行") and !hasAnyAncestor(hasTestTag("tag:旅行")), useUnmergedTree = true).assertCountEquals(0)
        saveScreenshot("tag-display-list-inline.png")
        compose.onNodeWithTag("navSettings").performClick()
        compose.onNodeWithTag("settingsArchive").performScrollTo().performClick()
        compose.waitUntil(10_000) { vm.state.page == UiPage.ARCHIVE && vm.state.memos.singleOrNull()?.name == archived.name }
        compose.onNode(feedTitle).assertTextEquals("归档")
        newMemo.assertDoesNotExist()
        compose.onNode(hasTestTag("memoLineText") and hasAnyAncestor(hasTestTag("memo:${archived.name}")), useUnmergedTree = true)
            .assertTextContains("归档正文", substring = true)
            .assertTextContains("#存档", substring = true)
        compose.onNodeWithTag("memo:${archived.name}").performClick()
        compose.runOnIdle { assertTrue(!vm.state.paneOpen); assertEquals(null, vm.state.editor) }
        compose.onNode(feedTitle).assertTextEquals("归档")
        compose.onAllNodesWithText("#存档").assertCountEquals(0)
        saveScreenshot("tag-display-archive-inline.png")
    }

    @Test fun loginNeverShowsNavigationAtEitherWidth() {
        val vm = start()
        compose.runOnIdle { vm.showLogin() }
        compose.waitUntil(10_000) { vm.state.page == UiPage.LOGIN }
        compose.onNodeWithTag("navNotes").assertDoesNotExist()
        compose.onNodeWithTag("newMemo").assertDoesNotExist()
        compose.runOnIdle { width.value = 1000.dp }
        compose.onNodeWithTag("navNotes").assertDoesNotExist()
        compose.onNodeWithTag("newMemo").assertDoesNotExist()
        compose.onNodeWithTag("server").assertExists()
    }

    @Test fun pullRefreshKeepsFiltersPreventsDuplicatesAndSeparatesPagination() {
        val memo = Memo("memos/refresh", "记录 #日常", "users/1", tags = listOf("日常"))
        val gateway = DrawerGateway(listOf(memo))
        val vm = start(gateway)
        compose.onNodeWithContentDescription("刷新笔记").assertDoesNotExist()
        compose.runOnIdle { vm.setTag("日常") }
        compose.waitUntil(10_000) { !vm.state.loading && vm.state.memos.size == 1 && gateway.lastQuery?.tag == "日常" }
        val before = gateway.listCalls.get()
        val gate = CompletableDeferred<Unit>()
        gateway.listGate = gate
        gateway.nextPageToken = "next"
        pullFeed()
        compose.waitUntil(10_000) { gateway.listCalls.get() == before + 1 }
        compose.onNodeWithTag("feedRefreshIndicator").assertIsDisplayed()
        saveScreenshot("pull-refresh-active.png")
        pullFeed()
        compose.runOnIdle {
            assertEquals(before + 1, gateway.listCalls.get())
            assertEquals("日常", vm.state.tag)
        }
        gate.complete(Unit)
        compose.waitUntil(10_000) { !vm.state.loading && vm.state.hasMore }
        compose.onNodeWithTag("memo:memos/refresh").assertIsDisplayed()

        val pageGate = CompletableDeferred<Unit>()
        gateway.listGate = pageGate
        compose.onNodeWithText("加载更多").performScrollTo().performClick()
        compose.waitUntil(10_000) { gateway.listCalls.get() == before + 2 }
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate)).assertCountEquals(0)
        saveScreenshot("pull-refresh-pagination.png")
        pageGate.complete(Unit)
        compose.waitUntil(10_000) { !vm.state.loading }

        gateway.listGate = null
        gateway.failure = java.io.IOException("fixture offline")
        compose.onNodeWithTag("feedList").performScrollToIndex(0)
        pullFeed()
        compose.waitUntil(10_000) { gateway.listCalls.get() == before + 3 && !vm.state.loading }
        compose.runOnIdle { assertTrue(vm.state.offline) }
        compose.onNodeWithTag("memo:memos/refresh").assertIsDisplayed()
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate)).assertCountEquals(0)
        saveScreenshot("pull-refresh-offline.png")
    }

    @Test fun pullRefreshWorksForEmptyResultsAndArchiveButNotDrafts() {
        val gateway = DrawerGateway()
        val vm = start(gateway)
        compose.runOnIdle { vm.setTag("不存在") }
        compose.waitUntil(10_000) { !vm.state.loading && gateway.listCalls.get() >= 2 }
        var before = gateway.listCalls.get()
        pullFeed()
        compose.waitUntil(10_000) { gateway.listCalls.get() == before + 1 && !vm.state.loading }
        compose.runOnIdle { assertEquals("不存在", vm.state.tag) }
        compose.onNodeWithText("没有找到记录").assertIsDisplayed()
        saveScreenshot("pull-refresh-empty.png")

        compose.onNodeWithTag("openSearch").performClick()
        compose.onNodeWithTag("search").performTextReplacement("无匹配正文")
        compose.onNodeWithContentDescription("执行搜索").assertIsEnabled().performClick()
        compose.waitUntil(10_000) { vm.search.state.keyword == "无匹配正文" && !vm.search.state.loading }
        compose.onNodeWithText("没有匹配的笔记").assertIsDisplayed()
        before = gateway.listCalls.get()
        pullFeed("searchResults")
        compose.waitUntil(10_000) { gateway.listCalls.get() == before + 1 && !vm.search.state.loading }
        compose.runOnIdle {
            assertEquals("无匹配正文", vm.search.state.keyword)
            assertEquals("不存在", vm.search.state.tag)
        }
        compose.onNodeWithTag("cancelSearch").performClick()

        compose.runOnIdle { width.value = 1000.dp; vm.navigate(UiPage.ARCHIVE) }
        compose.waitUntil(10_000) { !vm.state.loading && vm.state.page == UiPage.ARCHIVE }
        before = gateway.listCalls.get()
        pullFeed()
        compose.waitUntil(10_000) { gateway.listCalls.get() == before + 1 && !vm.state.loading }
        compose.onNodeWithText("归档为空").assertIsDisplayed()
        compose.onNodeWithContentDescription("刷新笔记").assertDoesNotExist()
        saveScreenshot("pull-refresh-archive-expanded.png")

        compose.runOnIdle { vm.navigate(UiPage.DRAFTS) }
        compose.waitUntil(10_000) { vm.state.page == UiPage.DRAFTS }
        before = gateway.listCalls.get()
        pullFeed()
        compose.runOnIdle { assertEquals(before, gateway.listCalls.get()) }
        compose.onNodeWithTag("feedRefreshIndicator").assertDoesNotExist()
    }

    private fun pullFeed(listTag: String = "feedList") {
        compose.onNodeWithTag(listTag).performTouchInput {
            swipe(Offset(width * .5f, height * .25f), Offset(width * .5f, height * .9f), 500)
        }
    }

    private fun pressBackUntil(done: () -> Boolean) {
        compose.waitForIdle()
        compose.runOnIdle { assertTrue("System Back must target the fixture window", compose.activity.hasWindowFocus()) }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitUntil(10_000) { done() }
        compose.waitForIdle()
    }

    private fun start(gateway: DrawerGateway = DrawerGateway()): MemaoViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "drawer_" + UUID.randomUUID().toString().replace("-", "")
        preferences = name
        val database = Room.inMemoryDatabaseBuilder(context, MemaoDatabase::class.java).build()
        val root = File(context.cacheDir, name).apply { mkdirs() }
        fixtureFiles = root
        val repo = MemaoRepository(context, gateway, TokenVault(context, name + "_tokens"), database, name, root)
        repository = repo
        runBlocking { repo.connect("https://fixture.invalid", "fixture-only-token") }
        lateinit var vm: MemaoViewModel
        compose.runOnUiThread {
            store = ViewModelStore()
            vm = ViewModelProvider(store!!, object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = MemaoViewModel(repo, context, SavedStateHandle()) as T
            })[MemaoViewModel::class.java]
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale.value)) {
                Box(Modifier.requiredWidth(width.value).requiredHeight(height.value).testTag("drawer-app-fixture")) {
                    MemaoApp(vm) { _, _ -> }
                }
            }
        }
        compose.waitUntil(10_000) { vm.state.accountId != null && !vm.state.loading }
        return vm
    }

    private fun saveScreenshot(name: String, tag: String = "drawer-app-fixture") {
        val root = File(compose.activity.filesDir, "qa").apply { mkdirs() }
        val image = compose.onNodeWithTag(tag).captureToImage()
        File(root, name).outputStream().use { out -> image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    private class DrawerGateway(val memos: List<Memo> = emptyList()) : MemosGateway {
        var publishes = 0
        val listCalls = AtomicInteger()
        @Volatile var listGate: CompletableDeferred<Unit>? = null
        @Volatile var nextPageToken = ""
        @Volatile var failure: Exception? = null
        @Volatile var lastQuery: MemoQuery? = null
        override suspend fun inspect(serverUrl: String, token: String) = ConnectionInfo("users/1", "测试账号", version = "26.11.3")
        override suspend fun list(account: Account, query: MemoQuery, pageToken: String): MemoPage {
            lastQuery = query
            listCalls.incrementAndGet()
            listGate?.await()
            failure?.let { throw it }
            return MemoPage(memos.filter {
                it.archived == query.archived && (query.keyword.isEmpty() || it.content.contains(query.keyword)) && (query.tag == null || query.tag in it.tags)
            }, nextPageToken)
        }
        override suspend fun tags(account: Account) = memos.flatMap { it.tags }.groupingBy { it }.eachCount().map { (tag, count) -> TagCount(tag, count) }
        override suspend fun get(account: Account, name: String): Memo = memos.first { it.name == name }
        override suspend fun create(account: Account, request: CreateMemo): Memo { publishes++; error("Must not publish") }
        override suspend fun update(account: Account, request: UpdateMemo): Memo { publishes++; error("Must not publish") }
        override suspend fun delete(account: Account, name: String) = error("Must not delete")
        override suspend fun upload(account: Account, request: UploadFile): Attachment = error("Must not upload")
        override suspend fun download(account: Account, attachment: Attachment, destination: File) = error("Must not download")
    }
}
