package com.smarthome.data.model

enum class SceneMode(
    val displayName: String,
    val emoji: String,
    val mqttValue: String,
    val description: String
) {
    HOME("回家模式", "🏠", "home", "开客厅灯·开空调·解锁门"),
    AWAY("离家模式", "🚶", "away", "关所有灯·关空调·锁门"),
    SLEEP("睡眠模式", "🌙", "sleep", "调暗夜间灯·低风速·关门"),
    MOVIE("观影模式", "🎬", "movie", "切换观影灯效·关闭其他照明"),
    PARTY("派对模式", "🎉", "party", "彩色律动灯·空调最大风")
}
