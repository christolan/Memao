package com.xiaojiwei.memao.data.remote

import com.xiaojiwei.memao.model.Account
import com.xiaojiwei.memao.model.MemosException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.time.Instant

internal class MemosPasswordAuth(
    private val readRefreshToken: (String) -> String?,
    private val replaceRefreshToken: (String, String, String) -> Boolean,
    private val execute: suspend (Request) -> Response,
) {
    private val locks = mutableMapOf<String, Mutex>()
    private val accessTokens = mutableMapOf<String, AccessToken>()

    suspend fun signIn(origin: HttpUrl, username: String, password: String): Session =
        session(origin, "SignIn", JSONObject().put("passwordCredentials",
            JSONObject().put("username", username).put("password", password)))

    suspend fun accessToken(account: Account, origin: HttpUrl): String {
        val key = account.credentialKey
        val lock = synchronized(locks) { locks.getOrPut("$key\n$origin") { Mutex() } }
        return lock.withLock {
            val refreshToken = readRefreshToken(key) ?: throw expired()
            val refreshBefore = Instant.now().plusSeconds(30)
            synchronized(accessTokens) {
                accessTokens.values.removeAll { it.expiresAt <= refreshBefore }
                accessTokens[key]?.takeIf { it.origin == origin }?.let { return@withLock it.value }
            }
            val session = session(origin, "RefreshToken", JSONObject(), refreshToken)
            withContext(NonCancellable) {
                if (!replaceRefreshToken(key, refreshToken, session.refreshToken)) throw expired()
                synchronized(accessTokens) { accessTokens[key] = session.accessToken }
            }
            session.accessToken.value
        }
    }

    private suspend fun session(
        origin: HttpUrl,
        method: String,
        payload: JSONObject,
        refreshToken: String? = null,
    ): Session {
        fun url(method: String) = origin.newBuilder().addPathSegments("memos.api.AuthService/$method").build()
        val target = url(method)
        val request = Request.Builder().url(target)
            .header("Connect-Protocol-Version", "1")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .apply { if (refreshToken != null) header("Cookie", "memos_refresh=$refreshToken") }
            .build()
        return execute(request).use { response ->
            when (response.code) {
                400 -> if (refreshToken == null) throw MemosException("用户名或密码错误", 400)
                401 -> throw if (refreshToken == null) MemosException("用户名或密码错误", 401) else expired()
                403 -> throw if (refreshToken == null) MemosException("服务器不允许此账号使用密码登录", 403) else expired()
                429 -> throw MemosException("认证请求过于频繁，请稍后重试", 429,
                    retryAfterSeconds = response.header("Retry-After")?.toLongOrNull()?.coerceIn(0, 86_400) ?: 0)
            }
            if (!response.isSuccessful) throw MemosException("服务器认证失败（${response.code}）", response.code)
            val result = JSONObject(response.body.string())
            val cookie = Cookie.parseAll(target, response.headers).firstOrNull {
                it.name == "memos_refresh" && it.matches(url("RefreshToken")) && it.value.isNotEmpty() &&
                    it.expiresAt > System.currentTimeMillis()
            } ?: throw MemosException("服务器未返回可用的登录会话")
            val token = AccessToken(result.getString("accessToken"), Instant.parse(result.getString("accessTokenExpireTime")), origin)
            Session(token, cookie.value)
        }
    }

    private fun expired() = MemosException("登录会话已过期，请重新登录", 401)

    class Session(val accessToken: AccessToken, val refreshToken: String)
    class AccessToken(val value: String, val expiresAt: Instant, val origin: HttpUrl)
}
