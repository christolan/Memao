package com.xiaojiwei.memao.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaojiwei.memao.ai.AiPolishClient
import com.xiaojiwei.memao.ai.AiProvider
import com.xiaojiwei.memao.ai.DEFAULT_POLISH_PROMPT
import com.xiaojiwei.memao.ui.theme.LocalMemaoColors
import com.xiaojiwei.memao.ui.theme.MmCorner
import kotlinx.coroutines.launch

@Composable
internal fun AiSettingsPage(vm: MemaoViewModel, modifier: Modifier = Modifier) {
    val c = LocalMemaoColors.current
    val config = vm.state.aiConfig
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var provider by remember { mutableStateOf(config.provider) }
    var deepSeekKey by remember { mutableStateOf("") }
    var openAiBaseUrl by remember { mutableStateOf(config.openAiBaseUrl) }
    var openAiKey by remember { mutableStateOf("") }
    var openAiModel by remember { mutableStateOf(config.openAiModel) }
    var prompt by remember { mutableStateOf(config.prompt) }
    var keyVisible by remember { mutableStateOf(false) }

    var baseUrlError by remember { mutableStateOf<String?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }
    var modelError by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    LaunchedEffect(config.openAiBaseUrl, config.openAiModel, config.prompt) {
        if (openAiBaseUrl.isEmpty() && config.openAiBaseUrl.isNotEmpty()) openAiBaseUrl = config.openAiBaseUrl
        if (openAiModel.isEmpty() && config.openAiModel.isNotEmpty()) openAiModel = config.openAiModel
    }

    val isDeepSeek = provider == AiProvider.DEEPSEEK
    val currentKey = if (isDeepSeek) deepSeekKey else openAiKey
    val currentKeySaved = if (isDeepSeek) config.deepSeekKeySaved else config.openAiKeySaved
    val hasProviderData = if (isDeepSeek) {
        config.deepSeekKeySaved || deepSeekKey.isNotBlank()
    } else {
        config.openAiKeySaved || config.openAiBaseUrl.isNotBlank() || config.openAiModel.isNotBlank() ||
            openAiKey.isNotBlank() || openAiBaseUrl.isNotBlank() || openAiModel.isNotBlank()
    }

    fun validateFields(requireCredentials: Boolean): Boolean {
        baseUrlError = if (!isDeepSeek && (requireCredentials || openAiBaseUrl.isNotBlank())) {
            AiPolishClient.validateBaseUrl(openAiBaseUrl)
        } else null
        keyError = if (requireCredentials && currentKey.isBlank() && !currentKeySaved) {
            "请填写 API Key。"
        } else null
        modelError = if (!isDeepSeek && requireCredentials && openAiModel.isBlank()) {
            "请填写模型名称。"
        } else null
        return baseUrlError == null && keyError == null && modelError == null
    }

    FloatingTopLayout(modifier.fillMaxSize().imePadding(), topBar = {
        MmTopBar("AI 排版", vm::back, compact = true)
    }) { topInset ->
        SettingsDetailContent(topInset) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("接口模式", Modifier.padding(horizontal = 8.dp), color = c.secondary, fontSize = 13.sp, lineHeight = 16.sp)
                SettingsOptions(
                    provider,
                    { next ->
                        if (provider != next) {
                            provider = next
                            keyVisible = false
                            baseUrlError = null
                            keyError = null
                            modelError = null
                            testResult = null
                        }
                    },
                    "aiProviderOptions",
                    listOf(
                        Triple(AiProvider.DEEPSEEK, AiProvider.DEEPSEEK.label, "aiProviderDeepSeek"),
                        Triple(AiProvider.OPENAI_COMPATIBLE, AiProvider.OPENAI_COMPATIBLE.label, "aiProviderOpenAi"),
                    ),
                    enabled = !testing,
                )
            }

            SettingsPanel {
                if (!isDeepSeek) {
                    MmField(
                        value = openAiBaseUrl,
                        onValueChange = { openAiBaseUrl = it; baseUrlError = null; testResult = null },
                        label = "Base URL",
                        placeholder = "https://api.openai.com/v1",
                        error = baseUrlError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                        inputTag = "aiBaseUrl",
                        enabled = !testing,
                    )
                }
                MmField(
                    value = currentKey,
                    onValueChange = {
                        if (isDeepSeek) deepSeekKey = it else openAiKey = it
                        keyError = null
                        testResult = null
                    },
                    label = "API Key",
                    placeholder = if (currentKeySaved) "留空则使用已保存的 API Key" else "粘贴 API Key",
                    error = keyError,
                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    inputTag = "aiApiKey",
                    enabled = !testing,
                    trailing = {
                        MmIconButton(
                            if (keyVisible) MmIcon.EYE_OFF else MmIcon.EYE,
                            if (keyVisible) "隐藏 API Key" else "显示 API Key",
                        ) { keyVisible = !keyVisible }
                    },
                )
                if (!isDeepSeek) {
                    MmField(
                        value = openAiModel,
                        onValueChange = { openAiModel = it; modelError = null; testResult = null },
                        label = "Model",
                        placeholder = "例如：gpt-4o-mini",
                        error = modelError,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                        inputTag = "aiModel",
                        enabled = !testing,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsOutlineButton(
                        label = if (testing) "正在测试…" else "测试连接",
                        onClick = {
                            if (!validateFields(requireCredentials = true)) return@SettingsOutlineButton
                            keyboard?.hide()
                            testing = true
                            testResult = null
                            scope.launch {
                                val result = vm.testAiConnection(provider, openAiBaseUrl, currentKey, openAiModel)
                                testing = false
                                testResult = result.fold(
                                    onSuccess = { true to "连接成功，接口可用。" },
                                    onFailure = { false to (it.message ?: "连接失败，请检查配置。") },
                                )
                            }
                        },
                        modifier = Modifier.testTag("aiTestConnection"),
                        enabled = !testing,
                    )
                    Box(
                        Modifier.heightIn(min = 44.dp)
                            .alpha(if (hasProviderData && !testing) 1f else .4f)
                            .clip(MmCorner.widget)
                            .clickable(enabled = hasProviderData && !testing, role = Role.Button) {
                                if (isDeepSeek) {
                                    deepSeekKey = ""
                                } else {
                                    openAiBaseUrl = ""
                                    openAiKey = ""
                                    openAiModel = ""
                                }
                                baseUrlError = null
                                keyError = null
                                modelError = null
                                testResult = null
                                vm.clearAiProvider(provider)
                            }
                            .testTag("aiClearProvider")
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("清除配置", color = c.danger, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
                testResult?.let { (ok, message) ->
                    Text(
                        message,
                        Modifier.padding(horizontal = 4.dp).testTag("aiTestResult"),
                        color = if (ok) c.positive else c.danger,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                }
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("排版提示词", color = c.secondary, fontSize = 13.sp, lineHeight = 16.sp)
                    Box(
                        Modifier.clip(MmCorner.widget)
                            .clickable(enabled = prompt != DEFAULT_POLISH_PROMPT && !testing, role = Role.Button) {
                                prompt = DEFAULT_POLISH_PROMPT
                            }
                            .alpha(if (prompt != DEFAULT_POLISH_PROMPT && !testing) 1f else .4f)
                            .testTag("aiResetPrompt")
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text("恢复默认", color = c.secondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                SettingsPanel {
                    MmField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = "",
                        placeholder = DEFAULT_POLISH_PROMPT,
                        singleLine = false,
                        inputTag = "aiPromptInput",
                        enabled = !testing,
                        inputModifier = Modifier.heightIn(min = 108.dp),
                    )
                    Text(
                        "调用时系统自动附带「仅返回修改后正文」的输出格式约束。",
                        Modifier.padding(horizontal = 4.dp),
                        color = c.secondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            SettingsOutlineButton(
                label = "保存",
                onClick = {
                    val hasAnyCredentialInput = currentKey.isNotBlank() || currentKeySaved ||
                        (!isDeepSeek && (openAiBaseUrl.isNotBlank() || openAiModel.isNotBlank()))
                    if (hasAnyCredentialInput && !validateFields(requireCredentials = true)) return@SettingsOutlineButton
                    keyboard?.hide()
                    vm.saveAiConfig(provider, openAiBaseUrl, currentKey, openAiModel, prompt)
                    if (isDeepSeek) deepSeekKey = "" else openAiKey = ""
                    testResult = null
                },
                modifier = Modifier.fillMaxWidth().testTag("aiSaveConfig"),
                enabled = !testing,
                primary = true,
            )
        }
    }
}
