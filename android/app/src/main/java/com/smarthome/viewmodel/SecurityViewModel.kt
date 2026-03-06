package com.smarthome.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.data.model.DeviceState
import com.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class SecurityViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HomeRepository.getInstance(application)

    val deviceState = repository.deviceState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceState()
    )

    fun openDoor() = repository.setDoor(true)
    fun closeDoor() = repository.setDoor(false)
    fun enrollFingerprint(id: Int = 0) = repository.enrollFingerprint(id)
}
