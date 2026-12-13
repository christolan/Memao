package com.xiaojiwei.memao.ui

import android.content.Context
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xiaojiwei.memao.data.local.ModelCodec
import com.xiaojiwei.memao.model.Account
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(AndroidJUnit4::class)
class EditorImeCompositionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = ViewModelStore()
    private lateinit var environment: RealTestEnvironment
    @Volatile private var connection: InputConnection? = null

    @After fun cleanFixture() {
        compose.runOnUiThread { store.clear() }
        if (::environment.isInitialized) environment.cleanup()
    }

    @Test fun sameFramePinyinRollbackKeepsCompositionAndCanCommitCandidate() {
        val account = start()
        compose.onNodeWithTag("newMemo").performClick()
        compose.waitUntil(10_000) { connection != null }
        val editor = compose.onNodeWithTag("editorBody").assertIsFocused()
        val initialConnection = compose.runOnIdle { checkNotNull(connection) }

        compose.runOnIdle { assertTrue(initialConnection.setComposingText("ni", 1)) }
        editor.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("ni")))

        compose.runOnIdle {
            assertTrue(initialConnection.setComposingText("ni h", 1))
            assertTrue(initialConnection.setComposingText("ni", 1))
        }
        editor.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("ni")))
        editor.assertIsFocused()
        compose.runOnIdle {
            assertSame(initialConnection, connection)
            assertTrue(initialConnection.commitText("你", 1))
        }

        editor.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("你")))
        compose.waitUntil(10_000) {
            runBlocking {
                environment.database.dao().drafts(account.id).singleOrNull()
                    ?.let { ModelCodec.draft(it.payload).content } == "你"
            }
        }
    }

    private fun start(): Account {
        environment = RealTestEnvironment(context)
        val vm = compose.runOnUiThread { environment.viewModel(store) }
        compose.setContent {
            InterceptPlatformTextInput(
                interceptor = { request, next ->
                    next.startInputMethod(PlatformTextInputMethodRequest { attributes ->
                        val created = request.createInputConnection(attributes)
                        connection = created
                        object : InputConnectionWrapper(created, false) {
                            override fun finishComposingText(): Boolean = true
                        }
                    })
                },
            ) {
                Box(Modifier.requiredWidth(420.dp)) { MemaoApp(vm) { _, _ -> } }
            }
        }
        compose.waitUntil(10_000) { vm.state.accountId == environment.account.id }
        return environment.account
    }
}
