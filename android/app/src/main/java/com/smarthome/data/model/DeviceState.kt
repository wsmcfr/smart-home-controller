package com.smarthome.data.model

data class DeviceState(
    // 连接状态
    val isConnected: Boolean = false,
    val isOnline: Boolean = false,

    // 环境传感器
    val roomTemperature: Float = 0f,
    val roomHumidity: Float = 0f,
    val waterTemperature: Float = 0f,

    // 客厅 - LED
    val ledOn: Boolean = false,
    val ledMode: LedMode = LedMode.DAILY,
    val ledBrightness: Int = 60,
    val ledColorR: Int = 255,
    val ledColorG: Int = 255,
    val ledColorB: Int = 255,

    // 客厅 - 油烟机
    val fanOn: Boolean = false,
    val fanSpeed: Int = 0,

    // 浴室 - 热水器
    val heaterOn: Boolean = false,
    val heaterTargetTemp: Float = 50f,
    val heaterCurrentTemp: Float = 0f,
    val heaterHeating: Boolean = false,

    // 卧室 - 空调/风扇
    val acOn: Boolean = false,
    val acSpeed: Int = 1,

    // 卧室 - 加湿器
    val humidifierOn: Boolean = false,

    // 浴室 - 窗户状态（从影子 window_state 同步）
    val windowOpen: Boolean = false,

    // 客厅 - 窗帘状态（从影子 curtain_state 同步）
    val curtainOpen: Boolean = false,

    // 雨滴传感器
    val rainDetected: Boolean = false,

    // 门禁
    val doorOpen: Boolean = false,
    val lastFingerprintTime: Long = 0L,
    val doorLogs: List<DoorLog> = emptyList(),

    // 指纹录入状态
    val fpEnrolling: Boolean = false,
    val fpEnrollStep: Int = 0,

    // 当前场景
    val currentScene: SceneMode? = null
)

data class DoorLog(
    val timestamp: Long,
    val action: String,
    val method: String  // "fingerprint", "app", "manual"
)
