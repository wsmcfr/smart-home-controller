package com.smarthome.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.data.model.DeviceState
import com.smarthome.data.mqtt.MqttConnectionState
import com.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HomeRepository.getInstance(application)

    val deviceState = repository.deviceState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceState()
    )

    val connectionState = repository.connectionState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        MqttConnectionState.Disconnected
    )

    init {
        viewModelScope.launch {
            repository.mqttConfigFlow.collect { config ->
                if (config.isValid) {
                    try {
                        repository.connectMqtt(config)
                    } catch (e: Exception) {
                        Log.e("DashboardViewModel", "自动连接失败: ${e.message}", e)
                    }
                }
            }
        }
    }

    fun toggleLed() {
        val current = deviceState.value.ledOn
        repository.setLedSwitch(!current)
    }

    fun toggleHeater() {
        val current = deviceState.value.heaterOn
        repository.setHeater(!current)
    }

    fun toggleAC() {
        val current = deviceState.value.acOn
        repository.setAC(!current)
    }

    fun toggleDoor() {
        val current = deviceState.value.doorOpen
        repository.setDoor(!current)
    }
}
