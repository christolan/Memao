package com.xiaojiwei.memao.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AiPolishClient(client: OkHttpClient = OkHttpClient()) {
    private val http = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .cookieJar(CookieJar.NO_COOKIES)
        .authenticator(Authenticator.NONE)
        .proxyAuthenticator(Authenticator.NONE)
        .cache(null)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun polish(endpoint: ResolvedAiEndpoint, content: String): String = withContext(Dispatchers.IO) {
        val url = normalizeCompletionsUrl(endpoint.baseUrl)
        val systemPrompt = endpoint.prompt.trim().ifEmpty { DEFAULT_POLISH_PROMPT } +
            "\n\n" + OUTPUT_FORMAT_SYSTEM_INSTRUCTION
        val payload = JSONObject()
            .put("model", endpoint.model.trim())
            .put("temperature", 0.2)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", content)),
            )
        val responseBody = execute(url, endpoint.apiKey, payload)
        val raw = extractContent(responseBody)
        sanitizePolishedText(raw, content)
    }

    suspend fun testConnection(baseUrl: String, apiKey: String, model: String) = withContext(Dispatchers.IO) {
        val url = normalizeCompletionsUrl(baseUrl)
        val payload = JSONObject()
            .put("model", model.trim())
            .put("max_tokens", 8)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "user").put("content", "Reply OK")),
            )
        val responseBody = execute(url, apiKey, payload)
        verifyTestResponse(responseBody)
        Unit
    }

    suspend fun fetchModels(baseUrl: String, apiKey: String): List<String> = withContext(Dispatchers.IO) {
        val url = normalizeModelsUrl(baseUrl)
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) throw AiPolishException("请填写 API Key。")
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $trimmedKey")
            .header("Accept", "application/json")
            .get()
            .build()
        val body = executeRequest(request)
        extractModels(body)
    }

    private suspend fun execute(url: HttpUrl, apiKey: String, payload: JSONObject): String {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) throw AiPolishException("请填写 API Key。")
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $trimmedKey")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeRequest(request)
    }

    private suspend fun executeRequest(request: Request): String {
        val response = try {
            awaitCall(http.newCall(request))
        } catch (error: SocketTimeoutException) {
            throw AiPolishException("请求超时，请检查网络或接口配置。", error)
        } catch (error: IOException) {
            throw AiPolishException("网络连接失败，请检查网络或接口地址。", error)
        }
        return response.use { res ->
            val body = res.body.string()
            if (!res.isSuccessful) {
                throw AiPolishException(mapHttpError(res.code, body))
            }
            body
        }
    }

    private suspend fun awaitCall(call: Call): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) continuation.resume(response) else response.close()
            }
        })
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val THINK_BLOCK = Regex("""<think>[\s\S]*?</think>\s*""")
        private val OUTER_FENCE = Regex("""^```[A-Za-z0-9_-]*\n([\s\S]*?)\n```$""")

        fun validateBaseUrl(raw: String): String? {
            val trimmed = raw.trim()
            val uri = runCatching { URI(trimmed) }.getOrNull()
                ?: return "请输入有效的 HTTP 或 HTTPS 接口地址。"
            if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
                return "请输入有效的 HTTP 或 HTTPS 接口地址。"
            }
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) {
                return "接口地址不应包含账号、查询参数或片段。"
            }
            return if (trimmed.toHttpUrlOrNull() == null) "请输入有效的 HTTP 或 HTTPS 接口地址。" else null
        }

        fun normalizeCompletionsUrl(raw: String): HttpUrl {
            validateBaseUrl(raw)?.let { throw AiPolishException(it) }
            val trimmed = raw.trim().trimEnd('/')
            val target = if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
            return target.toHttpUrlOrNull() ?: throw AiPolishException("请输入有效的 HTTP 或 HTTPS 接口地址。")
        }

        fun normalizeModelsUrl(raw: String): HttpUrl {
            validateBaseUrl(raw)?.let { throw AiPolishException(it) }
            val trimmed = raw.trim().trimEnd('/').removeSuffix("/chat/completions")
            val target = if (trimmed.endsWith("/models")) trimmed else "$trimmed/models"
            return target.toHttpUrlOrNull() ?: throw AiPolishException("请输入有效的 HTTP 或 HTTPS 接口地址。")
        }

        private fun extractModels(body: String): List<String> {
            val json = runCatching { JSONObject(body) }.getOrNull()
                ?: throw AiPolishException("模型列表返回格式异常。")
            val data = json.optJSONArray("data")
                ?: throw AiPolishException("未获取到可用模型列表。")
            val models = mutableListOf<String>()
            for (i in 0 until data.length()) {
                val id = data.optJSONObject(i)?.optString("id")?.trim().orEmpty()
                if (id.isNotEmpty() && id !in models) models += id
            }
            if (models.isEmpty()) throw AiPolishException("未获取到可用模型。")
            return models
        }

        private fun verifyTestResponse(body: String) {
            val json = runCatching { JSONObject(body) }.getOrNull()
                ?: throw AiPolishException("接口返回格式异常，无法解析响应。")
            val choices = json.optJSONArray("choices")
                ?: throw AiPolishException("接口未返回可用结果。")
            if (choices.length() == 0) throw AiPolishException("接口未返回可用结果。")
            val message = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw AiPolishException("接口未返回正文内容。")
            val content = message.optString("content")
            val reasoning = message.optString("reasoning_content")
            if (content.isBlank() && reasoning.isBlank()) {
                throw AiPolishException("AI 返回内容为空，请重试。")
            }
        }

        private fun extractContent(body: String): String {
            val json = runCatching { JSONObject(body) }.getOrNull()
                ?: throw AiPolishException("接口返回格式异常，无法解析响应。")
            val choices = json.optJSONArray("choices")
                ?: throw AiPolishException("接口未返回可用结果。")
            if (choices.length() == 0) throw AiPolishException("接口未返回可用结果。")
            val message = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw AiPolishException("接口未返回正文内容。")
            val content = message.optString("content")
            if (content.isBlank()) throw AiPolishException("AI 返回内容为空，请重试。")
            return content
        }

        private fun sanitizePolishedText(raw: String, original: String): String {
            var cleaned = raw.replace("\r\n", "\n").replace("\r", "\n")
            cleaned = THINK_BLOCK.replace(cleaned, "")
            val trimmed = cleaned.trim()
            if (!original.trimStart().startsWith("```")) {
                OUTER_FENCE.matchEntire(trimmed)?.let { cleaned = it.groupValues[1] }
            }
            if (!original.startsWith("\n")) cleaned = cleaned.trimStart('\n')
            if (!original.endsWith("\n")) cleaned = cleaned.trimEnd('\n')
            if (cleaned.isBlank()) throw AiPolishException("AI 返回内容为空，请重试。")
            return cleaned
        }

        private fun mapHttpError(code: Int, body: String): String {
            val serverMessage = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            }.getOrDefault("")
            return when (code) {
                401, 403 -> "API Key 无效或无权限，请检查配置。"
                404 -> "接口地址或模型名称不存在，请检查配置。"
                429 -> "请求过于频繁或额度不足，请稍后重试。"
                in 500..599 -> "AI 服务暂时不可用（$code），请稍后重试。"
                else -> if (serverMessage.isNotBlank()) "请求失败（$code）：$serverMessage" else "请求失败（$code），请检查配置。"
            }
        }
    }
}
