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
    "严格只输出一个 JSON 对象，不要输出任何解释、寒暄、思考过程或 Markdown 代码块包裹，格式为：{\"content\":\"修改后的完整正文\",\"tags\":[\"标签1\",\"标签2\"]}。" +
        "其中 content 仅做排版与明显错别字优化，保留原文已有 #标签，不要在 content 中新增 #；若正文无需修改，content 原样返回原文。" +
        "tags 为 0 到 5 个推荐单级标签（不含 #、不含 /、不含空格），必须取自正文非标题部分实际出现过的关键词或短语，优先精确复用提供的已有标签，不要重复推荐正文已有的 #标签，也不要推荐正文未出现的词。"

data class AiPolishResult(
    val content: String,
    val suggestedTags: List<String> = emptyList(),
)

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
