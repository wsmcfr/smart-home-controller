package com.smarthome.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.smarthome.data.api.CommandRequest
import com.smarthome.data.api.DeviceShadowResponse
import com.smarthome.data.api.HuaweiIoTApiService
import com.smarthome.data.api.TokenInterceptor
import com.smarthome.data.model.*
import com.smarthome.data.mqtt.MqttConfig
import com.smarthome.data.mqtt.MqttConnectionState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_home_prefs")

class HomeRepository(private val context: Context) {

    companion object {
        private const val TAG = "HomeRepository"
        val KEY_SERVER_URI = stringPreferencesKey("server_uri")
        val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        val KEY_PRODUCT_ID = stringPreferencesKey("product_id")
        val KEY_DEVICE_SECRET = stringPreferencesKey("device_secret")
        val KEY_AK = stringPreferencesKey("ak")
        val KEY_SK = stringPreferencesKey("sk")
        val KEY_IAM_DOMAIN = stringPreferencesKey("iam_domain")
        val KEY_PROJECT_ID = stringPreferencesKey("project_id")

        @Volatile
        private var INSTANCE: HomeRepository? = null

        fun getInstance(context: Context): HomeRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: HomeRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val scope = CoroutineScope(
        Dispatchers.IO + SupervisorJob() +
        CoroutineExceptionHandler { _, throwable ->
            if (throwable !is CancellationException) {
                Log.e(TAG, "协程未捕获异常: ${throwable.message}", throwable)
                _connectionState.value = MqttConnectionState.Error(throwable.message ?: "未知错误")
            }
        }
    )

    private val _deviceState = MutableStateFlow(DeviceState())
    val deviceState: StateFlow<DeviceState> = _deviceState.asStateFlow()

    /** 最近一次发送命令的时间戳（ms），用于宽限期内屏蔽影子覆盖） */
    @Volatile private var lastCommandTime = 0L
    private val CMD_GRACE_MS = 5000L  /* 命令发出后 5s 内不让影子覆盖控制状态 */

    private val _connectionState = MutableStateFlow<MqttConnectionState>(MqttConnectionState.Disconnected)
    val connectionState: StateFlow<MqttConnectionState> = _connectionState.asStateFlow()

    private var apiService: HuaweiIoTApiService? = null
    private var pollingJob: Job? = null
    private var currentConfig: MqttConfig = MqttConfig()

    // ---------- DataStore 配置读写 ----------

    val mqttConfigFlow: Flow<MqttConfig> = context.dataStore.data.map { prefs ->
        MqttConfig(
            serverUri = prefs[KEY_SERVER_URI] ?: "ssl://9f4b382df9.st1.iotda-app.cn-north-4.myhuaweicloud.com:8883",
            deviceId = prefs[KEY_DEVICE_ID] ?: "",
            productId = prefs[KEY_PRODUCT_ID] ?: "",
            deviceSecret = prefs[KEY_DEVICE_SECRET] ?: "",
            ak = prefs[KEY_AK] ?: "",
            sk = prefs[KEY_SK] ?: "",
            iamDomain = prefs[KEY_IAM_DOMAIN] ?: "",
            projectId = prefs[KEY_PROJECT_ID] ?: ""
        )
    }

    suspend fun saveMqttConfig(config: MqttConfig) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SERVER_URI] = config.serverUri
            prefs[KEY_DEVICE_ID] = config.deviceId
            prefs[KEY_PRODUCT_ID] = config.productId
            prefs[KEY_DEVICE_SECRET] = config.deviceSecret
            prefs[KEY_AK] = config.ak
            prefs[KEY_SK] = config.sk
            prefs[KEY_IAM_DOMAIN] = config.iamDomain
            prefs[KEY_PROJECT_ID] = config.projectId
        }
    }

    // ---------- REST API 连接与轮询 ----------

    fun connectMqtt(config: MqttConfig) {
        currentConfig = config
        if (!config.isValid) {
            _connectionState.value = MqttConnectionState.Error("请填写完整：设备ID、AK、SK、项目ID")
            return
        }
        setupApiService(config)
        startPolling(config)
    }

    fun disconnectMqtt() {
        pollingJob?.cancel()
        _connectionState.value = MqttConnectionState.Disconnected
    }

    private fun setupApiService(config: MqttConfig) {
        try {
            val client = OkHttpClient.Builder()
                .addInterceptor(TokenInterceptor(
                    iamUsername = { config.ak },
                    iamPassword = { config.sk },
                    iamDomain = { config.iamDomain.ifBlank { config.ak } }
                ))
                .build()
            apiService = Retrofit.Builder()
                .baseUrl(config.apiBaseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(HuaweiIoTApiService::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "API服务初始化失败: ${e.message}")
            _connectionState.value = MqttConnectionState.Error("服务器地址无效: ${e.message}")
        }
    }

    private fun startPolling(config: MqttConfig) {
        pollingJob?.cancel()
        _connectionState.value = MqttConnectionState.Connecting
        pollingJob = scope.launch {
            while (isActive) {
                try {
                    val shadow = apiService?.getDeviceShadow(config.projectId, config.deviceId)
                    shadow?.let { parseShadow(it) }
                    if (_connectionState.value !is MqttConnectionState.Connected) {
                        _connectionState.value = MqttConnectionState.Connected
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "设备影子获取失败: ${e.message}")
                    _connectionState.value = MqttConnectionState.Error(e.message ?: "API错误")
                    delay(5000)
                }
                delay(2000)
            }
        }
    }

    private fun parseShadow(shadow: DeviceShadowResponse) {
        val props = shadow.shadow.firstOrNull()?.reported?.properties ?: return
        /* 宽限期内（刚发过命令），控制状态保持本地乐观值，不被影子旧值覆盖 */
        val inGrace = System.currentTimeMillis() - lastCommandTime < CMD_GRACE_MS
        _deviceState.update { cur ->
            cur.copy(
                /* 传感器数据：始终从影子更新 */
                roomTemperature    = (props["temperature"]  as? Double)?.toFloat() ?: cur.roomTemperature,
                roomHumidity       = (props["humidity"]     as? Double)?.toFloat() ?: cur.roomHumidity,
                waterTemperature   = (props["water_temp"]   as? Double)?.toFloat() ?: cur.waterTemperature,
                heaterCurrentTemp  = (props["heater_temp"]  as? Double)?.toFloat() ?: cur.heaterCurrentTemp,
                /* 控制状态：宽限期内保留本地值，宽限期外才接受影子值 */
                doorOpen      = if (inGrace) cur.doorOpen      else (props["door_state"]   as? String)?.let { it == "open" } ?: cur.doorOpen,
                windowOpen    = if (inGrace) cur.windowOpen    else (props["window_state"]  as? String)?.let { it == "open" } ?: cur.windowOpen,
                curtainOpen   = if (inGrace) cur.curtainOpen   else (props["curtain_state"] as? String)?.let { it == "open" } ?: cur.curtainOpen,
                ledOn         = if (inGrace) cur.ledOn         else (props["led_on"]        as? Boolean) ?: cur.ledOn,
                ledMode       = if (inGrace) cur.ledMode       else LedMode.values().find { it.mqttValue == props["led_mode"] as? String } ?: cur.ledMode,
                ledBrightness = if (inGrace) cur.ledBrightness else (props["led_brightness"] as? Double)?.toInt() ?: cur.ledBrightness,
                heaterOn      = if (inGrace) cur.heaterOn      else (props["heater_on"]     as? Boolean) ?: cur.heaterOn,
                acOn          = if (inGrace) cur.acOn          else (props["ac_on"]         as? Boolean) ?: cur.acOn,
                humidifierOn  = if (inGrace) cur.humidifierOn  else (props["humidifier_on"] as? Boolean) ?: cur.humidifierOn,
                fanSpeed      = if (inGrace) cur.fanSpeed      else (props["fan_speed"]      as? Double)?.toInt() ?: cur.fanSpeed,
                fanOn         = if (inGrace) cur.fanOn         else ((props["fan_speed"]     as? Double)?.toInt() ?: 0) > 0,
                /* 传感器只读状态：始终从影子更新 */
                rainDetected  = (props["rain_detected"] as? Boolean) ?: cur.rainDetected,
                fpEnrolling   = (props["fp_enrolling"]  as? Boolean) ?: cur.fpEnrolling,
                fpEnrollStep  = (props["fp_enroll_step"] as? Double)?.toInt() ?: cur.fpEnrollStep,
                isOnline = true
            )
        }
    }

    // ---------- 命令下发（REST API） ----------

    private fun sendCommand(serviceId: String, commandName: String, paras: Map<String, Any>) {
        lastCommandTime = System.currentTimeMillis()  /* 开始宽限期，防止影子轮询回弹 */
        scope.launch {
            try {
                apiService?.sendCommand(
                    currentConfig.projectId,
                    currentConfig.deviceId,
                    CommandRequest(serviceId, commandName, paras)
                )
                Log.d(TAG, "命令已发送: $serviceId/$commandName $paras")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "命令发送失败: ${e.message}")
            }
        }
    }

    // ---------- 各设备控制方法 ----------

    fun setLedMode(mode: LedMode) {
        sendCommand("SmartHome", "SetLEDMode", mapOf("mode" to mode.mqttValue))
        _deviceState.update { it.copy(ledMode = mode, ledOn = true) }
    }

    fun setLedBrightness(brightness: Int) {
        sendCommand("SmartHome", "SetBrightness", mapOf("value" to brightness))
        _deviceState.update { it.copy(ledBrightness = brightness) }
    }

    fun setLedColor(r: Int, g: Int, b: Int) {
        sendCommand("SmartHome", "SetColor", mapOf("r" to r, "g" to g, "b" to b))
        _deviceState.update { it.copy(ledColorR = r, ledColorG = g, ledColorB = b) }
    }

    fun setLedSwitch(on: Boolean) {
        sendCommand("SmartHome", "SetLED", mapOf("switch" to if (on) "on" else "off"))
        _deviceState.update { it.copy(ledOn = on) }
    }

    fun setFanSpeed(speed: Int) {
        sendCommand("SmartHome", "SetFan", mapOf("speed" to speed))
        _deviceState.update { it.copy(fanSpeed = speed, fanOn = speed > 0) }
    }

    fun setHeater(on: Boolean) {
        sendCommand("SmartHome", "SetHeater", mapOf("switch" to if (on) "on" else "off"))
        _deviceState.update { it.copy(heaterOn = on) }
    }

    fun setHeaterTargetTemp(temp: Float) {
        sendCommand("SmartHome", "SetHeater", mapOf("target_temp" to temp))
        _deviceState.update { it.copy(heaterTargetTemp = temp) }
    }

    fun setWindow(open: Boolean) {
        sendCommand("SmartHome", "SetWindow", mapOf("state" to if (open) "open" else "close"))
        _deviceState.update { it.copy(windowOpen = open) }
    }

    fun setCurtain(open: Boolean) {
        sendCommand("SmartHome", "SetCurtain", mapOf("state" to if (open) "open" else "close"))
        _deviceState.update { it.copy(curtainOpen = open) }
    }

    fun enrollFingerprint(id: Int = 0) {
        sendCommand("SmartHome", "EnrollFP", mapOf("id" to id))
        _deviceState.update { it.copy(fpEnrolling = true, fpEnrollStep = 0) }
    }

    fun setAC(on: Boolean, speed: Int = 1) {
        sendCommand("SmartHome", "SetAC", mapOf("switch" to if (on) "on" else "off", "speed" to speed))
        _deviceState.update { it.copy(acOn = on, acSpeed = speed) }
    }

    fun setHumidifier(on: Boolean) {
        sendCommand("SmartHome", "SetHumidifier", mapOf("switch" to if (on) "on" else "off"))
        _deviceState.update { it.copy(humidifierOn = on) }
    }

    fun setDoor(open: Boolean) {
        sendCommand("SmartHome", "SetDoor", mapOf("state" to if (open) "open" else "close"))
        val log = DoorLog(System.currentTimeMillis(), if (open) "开门" else "关门", "app")
        _deviceState.update { state ->
            state.copy(
                doorOpen = open,
                doorLogs = (listOf(log) + state.doorLogs).take(10)
            )
        }
    }

    fun setScene(scene: SceneMode) {
        sendCommand("SmartHome", "SetScene", mapOf("name" to scene.mqttValue))
        _deviceState.update { it.copy(currentScene = scene) }
    }
}
