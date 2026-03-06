package com.smarthome.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.data.model.DeviceState
import com.smarthome.data.model.SceneMode
import com.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class ScenesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HomeRepository.getInstance(application)

    val deviceState = repository.deviceState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceState()
    )

    fun activateScene(scene: SceneMode) = repository.setScene(scene)
}
