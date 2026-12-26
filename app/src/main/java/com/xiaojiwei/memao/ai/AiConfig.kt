package com.xiaojiwei.memao.ai

enum class AiProvider(val storageKey: String, val label: String) {
    DEEPSEEK("deepseek", "DeepSeek"),
    OPENAI_COMPATIBLE("openai_compatible", "OpenAI 兼容"),
}

const val DEEPSEEK_BASE_URL = "https://api.deepseek.com/v1"
const val DEEPSEEK_MODEL = "deepseek-chat"

const val DEFAULT_POLISH_PROMPT =
    "仅优化空行、有序/无序列表等排版与明显错别字，不改动正文原意与口吻，保留 #标签、链接、图片引用与代码块。"

const val OUTPUT_FORMAT_SYSTEM_INSTRUCTION =
    "严格只输出修改后的完整正文，不要输出任何解释、说明、寒暄或额外 Markdown 代码块包裹。如果原文无需修改，原样输出原文。"

data class AiConfig(
    val provider: AiProvider = AiProvider.DEEPSEEK,
    val deepSeekKeySaved: Boolean = false,
    val deepSeekModel: String = DEEPSEEK_MODEL,
    val openAiBaseUrl: String = "",
    val openAiModel: String = "",
    val openAiKeySaved: Boolean = false,
    val prompt: String = DEFAULT_POLISH_PROMPT,
) {
    val isConfigured: Boolean
        get() = when (provider) {
            AiProvider.DEEPSEEK -> deepSeekKeySaved
            AiProvider.OPENAI_COMPATIBLE ->
                openAiBaseUrl.isNotBlank() && openAiModel.isNotBlank() && openAiKeySaved
        }

    val summary: String
        get() = if (isConfigured) provider.label else "未配置"
}

data class ResolvedAiEndpoint(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val prompt: String,
)

class AiPolishException(message: String, cause: Throwable? = null) : Exception(message, cause)
