package com.smarthome.data.api

import android.util.Log
import com.google.gson.JsonObject
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

private const val TAG = "TokenInterceptor"

class TokenInterceptor(
    private val iamUsername: () -> String,
    private val iamPassword: () -> String,
    private val iamDomain: () -> String = iamUsername  // 默认 domain = username
) : Interceptor {

    @Volatile private var token: String? = null
    @Volatile private var tokenExpiry: Long = 0

    companion object {
        private const val FAIL_COOLDOWN_MS = 60_000L // 失败后冷却60秒，防止频繁请求锁账号
        // 跨实例共享，防止多个 TokenInterceptor 实例各自独立计时而绕过冷却
        @Volatile var lastFailTime: Long = 0
        // 保存最近一次失败的具体原因，显示给用户看
        @Volatile var lastErrorReason: String = ""
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val t = ensureToken() ?: throw IOException(
            if (lastErrorReason.isNotBlank()) "IAM认证失败: $lastErrorReason"
            else "IAM Token 获取失败，请检查IAM用户名和密码"
        )
        val request = chain.request().newBuilder()
            .header("X-Auth-Token", t)
            .header("Content-Type", "application/json")
            .build()
        val response = chain.proceed(request)
        if (response.code == 401) {
            response.close()
            clearToken()
            val newToken = ensureToken() ?: throw IOException("IAM Token 已过期且刷新失败")
            val retryRequest = chain.request().newBuilder()
                .header("X-Auth-Token", newToken)
                .header("Content-Type", "application/json")
                .build()
            return chain.proceed(retryRequest)
        }
        return response
    }

    private fun ensureToken(): String? {
        val t = token
        if (t != null && System.currentTimeMillis() < tokenExpiry) return t
        return fetchToken()
    }

    private fun fetchToken(): String? {
        val username = iamUsername().trim()
        val password = iamPassword().trim()
        if (username.isBlank() || password.isBlank()) return null
        // 失败后冷却，防止频繁请求导致账号被锁
        val now = System.currentTimeMillis()
        if (now - lastFailTime < FAIL_COOLDOWN_MS) {
            val remain = (FAIL_COOLDOWN_MS - (now - lastFailTime)) / 1000
            Log.w(TAG, "IAM Token 冷却中，距下次重试还有 ${remain}s")
            Companion.lastErrorReason = "${Companion.lastErrorReason} (${remain}s后重试)"
            return null
        }
        return try {
            // 用 Gson 构建 JSON，自动处理密码中的特殊字符
            val domainName = iamDomain().trim().ifBlank { username }
            val domain = JsonObject().apply { addProperty("name", domainName) }
            val user = JsonObject().apply {
                addProperty("name", username)
                addProperty("password", password)
                add("domain", domain)
            }
            val pwdObj = JsonObject().apply { add("user", user) }
            val identity = JsonObject().apply {
                add("methods", com.google.gson.JsonArray().apply { add("password") })
                add("password", pwdObj)
            }
            val project = JsonObject().apply { addProperty("name", "cn-north-4") }
            val scope = JsonObject().apply { add("project", project) }
            val auth = JsonObject().apply {
                add("identity", identity)
                add("scope", scope)
            }
            val root = JsonObject().apply { add("auth", auth) }
            val json = root.toString()
            Log.d(TAG, "IAM 请求: domain=$domainName, user=$username, pwd=***")
            val body = json.toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("https://iam.cn-north-4.myhuaweicloud.com/v3/auth/tokens")
                .post(body)
                .build()
            val response = OkHttpClient().newCall(request).execute()
            Log.d(TAG, "IAM 响应码: ${response.code}")
            if (response.code == 201) {
                val newToken = response.header("X-Subject-Token")
                token = newToken
                tokenExpiry = System.currentTimeMillis() + 20 * 3600 * 1000L
                Log.i(TAG, "IAM Token 获取成功")
                newToken
            } else {
                val errBody = response.body?.string() ?: ""
                Log.e(TAG, "IAM Token 失败: ${response.code} $errBody")
                // 提取 message 字段给用户看
                val msgMatch = Regex(""""message"\s*:\s*"([^"]+)"""").find(errBody)
                Companion.lastErrorReason = msgMatch?.groupValues?.get(1)
                    ?: "HTTP ${response.code}"
                Companion.lastFailTime = System.currentTimeMillis()
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "IAM Token 异常: ${e.message}")
            Companion.lastErrorReason = e.message ?: "网络异常"
            Companion.lastFailTime = System.currentTimeMillis()
            null
        }
    }

    fun clearToken() {
        token = null
        tokenExpiry = 0
    }
}
