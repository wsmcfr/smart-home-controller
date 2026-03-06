package com.smarthome.data.api

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class HuaweiSignInterceptor(
    private val ak: () -> String,
    private val sk: () -> String
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val currentAk = ak()
        val currentSk = sk()
        if (currentAk.isBlank() || currentSk.isBlank()) return chain.proceed(original)
        return chain.proceed(sign(original, currentAk, currentSk))
    }

    private fun sign(request: Request, ak: String, sk: String): Request {
        val datetime = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())

        val host = request.url.host
        val canonicalUri = request.url.encodedPath.ifEmpty { "/" }
        val canonicalQuery = request.url.query
            ?.split("&")?.sorted()?.joinToString("&") ?: ""

        val bodyBytes = request.body?.let {
            val buf = Buffer(); it.writeTo(buf); buf.readByteArray()
        } ?: ByteArray(0)

        val payloadHash = sha256Hex(bodyBytes)
        val hasBody = bodyBytes.isNotEmpty()
        val signedHeaders = if (hasBody) "content-type;host;x-sdk-date" else "host;x-sdk-date"
        val canonicalHeaders = buildString {
            if (hasBody) append("content-type:application/json\n")
            append("host:$host\n")
            append("x-sdk-date:$datetime\n")
        }

        val canonicalRequest = "${request.method}\n$canonicalUri\n$canonicalQuery\n" +
                "$canonicalHeaders\n$signedHeaders\n$payloadHash"
        val stringToSign = "SDK-HMAC-SHA256\n$datetime\n${sha256Hex(canonicalRequest)}"
        val signature = hmacHex(sk.toByteArray(Charsets.UTF_8), stringToSign)
        val authorization = "SDK-HMAC-SHA256 Access=$ak, SignedHeaders=$signedHeaders, Signature=$signature"

        return request.newBuilder()
            .header("Host", host)
            .header("X-Sdk-Date", datetime)
            .header("Authorization", authorization)
            .apply { if (hasBody) header("Content-Type", "application/json") }
            .build()
    }

    private fun sha256Hex(input: String) = sha256Hex(input.toByteArray(Charsets.UTF_8))
    private fun sha256Hex(input: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(input).joinToString("") { "%02x".format(it) }

    private fun hmacHex(key: ByteArray, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
