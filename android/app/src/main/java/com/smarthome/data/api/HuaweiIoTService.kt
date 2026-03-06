package com.smarthome.data.api

import com.google.gson.annotations.SerializedName
import retrofit2.http.*

// ---------- 设备影子响应 ----------

data class DeviceShadowResponse(
    @SerializedName("device_id") val deviceId: String,
    val shadow: List<ShadowEntry>
)

data class ShadowEntry(
    @SerializedName("service_id") val serviceId: String,
    val reported: ShadowData?,
    val desired: ShadowData?
)

data class ShadowData(
    val properties: Map<String, Any>?,
    @SerializedName("event_time") val eventTime: String?
)

// ---------- 命令下发请求 ----------

data class CommandRequest(
    @SerializedName("service_id") val serviceId: String,
    @SerializedName("command_name") val commandName: String,
    val paras: Map<String, Any>,
    @SerializedName("send_strategy") val sendStrategy: String = "immediately"
)

// ---------- Retrofit 接口 ----------

interface HuaweiIoTApiService {

    @GET("/v5/iot/{project_id}/devices/{device_id}/shadow")
    suspend fun getDeviceShadow(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String
    ): DeviceShadowResponse

    @POST("/v5/iot/{project_id}/devices/{device_id}/commands")
    suspend fun sendCommand(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String,
        @Body command: CommandRequest
    ): Any
}
