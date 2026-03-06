package com.smarthome.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.data.model.DeviceState
import com.smarthome.data.model.LedMode
import com.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class LivingRoomViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HomeRepository.getInstance(application)

    val deviceState = repository.deviceState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceState()
    )

    fun setLedMode(mode: LedMode) = repository.setLedMode(mode)
    fun setLedBrightness(brightness: Int) = repository.setLedBrightness(brightness)
    fun setLedColor(r: Int, g: Int, b: Int) = repository.setLedColor(r, g, b)
    fun setLedSwitch(on: Boolean) = repository.setLedSwitch(on)
    fun setFanSpeed(speed: Int) = repository.setFanSpeed(speed)
    fun setCurtain(open: Boolean) = repository.setCurtain(open)
}
