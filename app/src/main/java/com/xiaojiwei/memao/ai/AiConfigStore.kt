package com.xiaojiwei.memao.ai

import android.content.Context
import com.xiaojiwei.memao.data.local.TokenVault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AiConfigStore(
    context: Context,
    preferencesName: String = "memao_ai_preferences",
    credentialsName: String = "memao_ai_credentials",
) {
    private val preferences = context.applicationContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    private val vault = TokenVault(context.applicationContext, credentialsName)
    private val mutableConfig = MutableStateFlow(readConfig())

    val config: StateFlow<AiConfig> = mutableConfig.asStateFlow()

    @Synchronized
    fun savedApiKey(provider: AiProvider): String? = vault.get(provider.storageKey)?.takeIf { it.isNotBlank() }

    @Synchronized
    fun resolveEndpoint(): ResolvedAiEndpoint? {
        val current = mutableConfig.value
        val key = savedApiKey(current.provider) ?: return null
        val prompt = current.prompt.trim().ifEmpty { DEFAULT_POLISH_PROMPT }
        return when (current.provider) {
            AiProvider.DEEPSEEK -> ResolvedAiEndpoint(
                DEEPSEEK_BASE_URL,
                key,
                current.deepSeekModel.trim().ifEmpty { DEEPSEEK_MODEL },
                prompt,
            )
            AiProvider.OPENAI_COMPATIBLE -> {
                val baseUrl = current.openAiBaseUrl.trim()
                val model = current.openAiModel.trim()
                if (baseUrl.isEmpty() || model.isEmpty()) null else ResolvedAiEndpoint(baseUrl, key, model, prompt)
            }
        }
    }

    @Synchronized
    fun save(
        provider: AiProvider,
        baseUrl: String,
        apiKeyInput: String,
        model: String,
        prompt: String,
    ) {
        val trimmedKey = apiKeyInput.trim()
        if (trimmedKey.isNotEmpty()) {
            vault.put(provider.storageKey, trimmedKey)
        }
        val normalizedPrompt = prompt.trim().ifEmpty { DEFAULT_POLISH_PROMPT }
        val edit = preferences.edit()
            .putString(KEY_PROVIDER, provider.storageKey)
            .putString(KEY_PROMPT, normalizedPrompt)
        if (provider == AiProvider.DEEPSEEK) {
            edit.putString(KEY_DEEPSEEK_MODEL, model.trim().ifEmpty { DEEPSEEK_MODEL })
        } else {
            edit.putString(KEY_OPENAI_BASE_URL, baseUrl.trim())
                .putString(KEY_OPENAI_MODEL, model.trim())
        }
        check(edit.commit()) { "无法保存 AI 排版配置" }
        mutableConfig.value = readConfig()
    }

    @Synchronized
    fun clearProvider(provider: AiProvider) {
        vault.remove(provider.storageKey)
        if (provider == AiProvider.DEEPSEEK) {
            check(preferences.edit().remove(KEY_DEEPSEEK_MODEL).commit()) { "无法清除 AI 接口配置" }
        } else {
            check(
                preferences.edit()
                    .remove(KEY_OPENAI_BASE_URL)
                    .remove(KEY_OPENAI_MODEL)
                    .commit(),
            ) { "无法清除 AI 接口配置" }
        }
        mutableConfig.value = readConfig()
    }

    private fun readConfig(): AiConfig {
        val providerKey = preferences.getString(KEY_PROVIDER, AiProvider.DEEPSEEK.storageKey)
        val provider = AiProvider.entries.firstOrNull { it.storageKey == providerKey } ?: AiProvider.DEEPSEEK
        return AiConfig(
            provider = provider,
            deepSeekKeySaved = !vault.get(AiProvider.DEEPSEEK.storageKey).isNullOrBlank(),
            deepSeekModel = preferences.getString(KEY_DEEPSEEK_MODEL, null)?.takeIf { it.isNotBlank() } ?: DEEPSEEK_MODEL,
            openAiBaseUrl = preferences.getString(KEY_OPENAI_BASE_URL, "").orEmpty(),
            openAiModel = preferences.getString(KEY_OPENAI_MODEL, "").orEmpty(),
            openAiKeySaved = !vault.get(AiProvider.OPENAI_COMPATIBLE.storageKey).isNullOrBlank(),
            prompt = preferences.getString(KEY_PROMPT, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_POLISH_PROMPT,
        )
    }

    private companion object {
        const val KEY_PROVIDER = "provider"
        const val KEY_DEEPSEEK_MODEL = "deepseek_model"
        const val KEY_OPENAI_BASE_URL = "openai_base_url"
        const val KEY_OPENAI_MODEL = "openai_model"
        const val KEY_PROMPT = "prompt"
    }
}
