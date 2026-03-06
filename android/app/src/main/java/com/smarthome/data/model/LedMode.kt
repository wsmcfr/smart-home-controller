package com.smarthome.data.model

enum class LedMode(val displayName: String, val mqttValue: String) {
    DAILY("日常模式", "daily"),
    MOVIE("观影模式", "movie"),
    GUEST("会客模式", "guest"),
    NIGHT("夜间模式", "night"),
    PARTY("派对模式", "party"),
    FESTIVAL("节日模式", "festival"),
    CUSTOM("自定义", "custom")
}
