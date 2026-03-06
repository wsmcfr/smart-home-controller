package com.smarthome.data.mqtt

import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MqttConfig(
    val serverUri: String = "ssl://9f4b382df9.st1.iotda-app.cn-north-4.myhuaweicloud.com:8883",
    val deviceId: String = "",
    val productId: String = "",
    val deviceSecret: String = "",
    val ak: String = "",          // IAM 用户名（子用户名）
    val sk: String = "",          // IAM 密码
    val iamDomain: String = "",   // IAM 账户名（主账号名）
    val projectId: String = "",
    val keepAliveInterval: Int = 60,
    val connectionTimeout: Int = 30,
    val cleanSession: Boolean = true
) {
    private val timestamp: String
        get() {
            val sdf = SimpleDateFormat("yyyyMMddHH", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date())
        }

    val clientId: String
        get() = "${ak}_0_0_${timestamp}"

    val username: String
        get() = ak

    val password: String
        get() = hmacSha256(sk, timestamp)

    val downTopic: String
        get() = "\$oc/devices/$deviceId/sys/messages/down"

    val upTopic: String
        get() = "\$oc/devices/$deviceId/sys/properties/report"

    val commandTopic: String
        get() = "\$oc/devices/$deviceId/sys/commands/#"

    val isValid: Boolean
        get() = deviceId.isNotBlank() && ak.isNotBlank() && sk.isNotBlank() && projectId.isNotBlank()

    val apiBaseUrl: String
        get() = "https://" + serverUri
            .removePrefix("ssl://").removePrefix("tcp://")
            .substringBefore(":") + "/"

    private fun hmacSha256(key: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

object MqttTopics {
    fun downTopic(deviceId: String) = "\$oc/devices/$deviceId/sys/messages/down"
    fun upTopic(deviceId: String) = "\$oc/devices/$deviceId/sys/properties/report"
    fun commandTopic(deviceId: String) = "\$oc/devices/$deviceId/sys/commands/#"
}
