
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

import com.example.autolog.data.repository.MaintenanceRepository

class MaintenanceViewModelFactory(
    private val repository: MaintenanceRepository,
    private val carId: Long
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (modelClass.isAssignableFrom(
                MaintenanceViewModel::class.java
            )
        ) {
            return MaintenanceViewModel(
                repository = repository,
                carId = carId
            ) as T
        }

        throw IllegalArgumentException(
            "Неизвестный класс ViewModel"
        )
    }
}
