package com.xiaojiwei.memao.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xiaojiwei.memao.model.MemoQuery
import com.xiaojiwei.memao.model.newUid
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdaptiveEditorTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val store = ViewModelStore()
    private var environment: RealTestEnvironment? = null

    @After fun clean() {
        compose.runOnUiThread { store.clear() }
        environment?.cleanup()
    }

    @Test fun changingWindowWidthKeepsDraftCursorPreviewAndNeverPublishes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val env = RealTestEnvironment(context).also { environment = it }
        val marker = "real-${newUid().take(8)}"
        val content = "$marker 第一行记录\n折叠后继续编辑 #日常"
        lateinit var vm: MemaoViewModel
        compose.runOnUiThread { vm = env.viewModel(store) }
        val width = mutableStateOf(420.dp)
        compose.setContent { Box(Modifier.requiredWidth(width.value).fillMaxHeight()) { MemaoApp(vm) { _, _ -> } } }
        compose.waitUntil(10_000) { vm.state.accountId == env.account.id }
        compose.onNodeWithTag("newMemo").performClick()
        compose.waitUntil(10_000) { vm.state.editor != null }
        compose.onNodeWithTag("editorBody").performTextInput(content)
        compose.onNodeWithTag("editorBody").performTextInputSelection(TextRange(2, 5))
        val draftId = vm.state.editor!!.id
        compose.onNodeWithTag("editorBody").assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2, 5)))
        compose.runOnIdle {
            assertEquals("设置选区后、改变宽度之前", 2, vm.state.editor!!.cursorStart)
            assertEquals("设置选区后、改变宽度之前", 5, vm.state.editor!!.cursorEnd)
            width.value = 1000.dp
        }
        compose.waitForIdle()
        compose.onNodeWithTag("editorBody").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(content)))
        compose.runOnIdle {
            assertEquals(draftId, vm.state.editor!!.id)
            assertEquals(2, vm.state.editor!!.cursorStart)
            assertEquals(5, vm.state.editor!!.cursorEnd)
            width.value = 600.dp
        }
        compose.waitForIdle()
        compose.onNodeWithTag("editorBody").assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2, 5)))
        compose.runOnIdle {
            width.value = 420.dp
        }
        compose.waitForIdle()
        compose.onNodeWithTag("editorBody").assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2, 5)))
        compose.onNodeWithText("预览", useUnmergedTree = true).performClick()
        compose.runOnIdle { width.value = 1000.dp }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(true, vm.state.preview)
            assertEquals(draftId, vm.state.editor!!.id)
            assertEquals(2, vm.state.editor!!.cursorStart)
            assertEquals(5, vm.state.editor!!.cursorEnd)
            width.value = 420.dp
        }
        compose.waitForIdle()
        compose.onNodeWithText("编辑", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("editorBody").assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2, 5)))
        compose.runOnUiThread { vm.flushOnStop() }
        compose.waitUntil(10_000) { !vm.state.saving }
        val persisted = runBlocking { env.repository.getDraft(vm.state.accountId!!, draftId) }
        assertEquals(content, persisted.content)
        assertEquals(2, persisted.cursorStart)
        assertEquals(5, persisted.cursorEnd)
        compose.waitUntil(10_000) { !vm.state.sending }
        assertEquals(0, env.memos(MemoQuery(keyword = marker)).memos.size)
    }
}
