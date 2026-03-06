package com.smarthome.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.data.model.DeviceState
import com.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class BedroomViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HomeRepository.getInstance(application)

    val deviceState = repository.deviceState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceState()
    )

    fun setAC(on: Boolean) = repository.setAC(on, deviceState.value.acSpeed)
    fun setACSpeed(speed: Int) = repository.setAC(deviceState.value.acOn, speed)
    fun setHumidifier(on: Boolean) = repository.setHumidifier(on)
}
