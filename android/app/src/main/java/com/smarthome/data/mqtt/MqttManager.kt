package com.smarthome.data.mqtt

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import javax.net.ssl.SSLContext

private const val TAG = "MqttManager"

sealed class MqttConnectionState {
    object Disconnected : MqttConnectionState()
    object Connecting : MqttConnectionState()
    object Connected : MqttConnectionState()
    data class Error(val message: String) : MqttConnectionState()
}

class MqttManager(private val context: Context) {

    private var client: MqttClient? = null
    private val gson = Gson()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _connectionState = MutableStateFlow<MqttConnectionState>(MqttConnectionState.Disconnected)
    val connectionState: StateFlow<MqttConnectionState> = _connectionState.asStateFlow()

    private val _messages = MutableSharedFlow<Pair<String, String>>(replay = 0)
    val messages: SharedFlow<Pair<String, String>> = _messages.asSharedFlow()

    private var config: MqttConfig = MqttConfig()
    private var reconnectJob: Job? = null
    private var reconnectDelay = 1000L

    fun connect(mqttConfig: MqttConfig) {
        reconnectJob?.cancel()
        reconnectDelay = 1000L
        config = mqttConfig
        if (!config.isValid) {
            _connectionState.value = MqttConnectionState.Error("配置信息不完整，请检查设备ID/AK/SK")
            return
        }
        scope.launch { doConnect() }
    }

    private suspend fun doConnect() {
        _connectionState.value = MqttConnectionState.Connecting
        try {
            client?.disconnect()
            client = MqttClient(config.serverUri, config.clientId, MemoryPersistence())

            val options = MqttConnectOptions().apply {
                userName = config.username
                password = config.password.toCharArray()
                isCleanSession = config.cleanSession
                keepAliveInterval = config.keepAliveInterval
                connectionTimeout = config.connectionTimeout
                isAutomaticReconnect = false
                if (config.serverUri.startsWith("ssl://")) {
                    socketFactory = SSLContext.getInstance("TLS").apply {
                        init(null, null, null)
                    }.socketFactory
                }
            }

            client?.setCallback(object : MqttCallback {
                override fun connectionLost(cause: Throwable?) {
                    Log.w(TAG, "连接断开: ${cause?.message}")
                    _connectionState.value = MqttConnectionState.Disconnected
                    scheduleReconnect()
                }

                override fun messageArrived(topic: String, message: MqttMessage) {
                    val payload = String(message.payload)
                    Log.d(TAG, "收到消息 [$topic]: $payload")
                    scope.launch { _messages.emit(Pair(topic, payload)) }
                }

                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })

            withContext(Dispatchers.IO) {
                client?.connect(options)
            }

            client?.subscribe(config.upTopic, 1)
            client?.subscribe(config.commandTopic, 1)

            reconnectDelay = 1000L
            _connectionState.value = MqttConnectionState.Connected
            Log.i(TAG, "MQTT 连接成功")

        } catch (e: CancellationException) {
            Log.w(TAG, "连接任务被取消")
            throw e
        } catch (e: MqttSecurityException) {
            val msg = "认证失败(${e.reasonCode})，请检查AK/SK是否正确"
            Log.e(TAG, "MQTT 认证失败: ${e.message}, reasonCode=${e.reasonCode}")
            _connectionState.value = MqttConnectionState.Error(msg)
        } catch (e: MqttException) {
            val msg = "连接失败(${e.reasonCode}): ${e.message}"
            Log.e(TAG, "MQTT 连接失败: reasonCode=${e.reasonCode}, msg=${e.message}")
            _connectionState.value = MqttConnectionState.Error(msg)
            scheduleReconnect()
        } catch (e: Exception) {
            Log.e(TAG, "MQTT 连接异常: ${e.javaClass.simpleName}: ${e.message}")
            _connectionState.value = MqttConnectionState.Error("${e.javaClass.simpleName}: ${e.message}")
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(reconnectDelay)
            reconnectDelay = minOf(reconnectDelay * 2, 32000L)
            Log.i(TAG, "尝试重连... 延迟=${reconnectDelay}ms")
            doConnect()
        }
    }

    fun publish(topic: String, payload: Map<String, Any>, qos: Int = 1) {
        scope.launch {
            try {
                val json = gson.toJson(payload)
                val message = MqttMessage(json.toByteArray()).apply {
                    this.qos = qos
                    isRetained = false
                }
                client?.publish(topic, message)
                Log.d(TAG, "发布消息 [$topic]: $json")
            } catch (e: Exception) {
                Log.e(TAG, "发布失败: ${e.message}")
            }
        }
    }

    fun publishCommand(serviceId: String, commandName: String, paras: Map<String, Any>) {
        val payload = mapOf(
            "service_id" to serviceId,
            "command_name" to commandName,
            "paras" to paras
        )
        publish(config.downTopic, payload)
    }

    fun disconnect() {
        reconnectJob?.cancel()
        scope.launch {
            try {
                client?.disconnect()
                client = null
                _connectionState.value = MqttConnectionState.Disconnected
            } catch (e: Exception) {
                Log.e(TAG, "断开失败: ${e.message}")
            }
        }
    }

    fun isConnected() = client?.isConnected == true

    fun release() {
        disconnect()
        scope.cancel()
    }
}
