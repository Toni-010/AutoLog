
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

import com.example.autolog.data.repository.ReminderRepository

class ReminderViewModelFactory(
    private val repository: ReminderRepository,
    private val carId: Long
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (
            modelClass.isAssignableFrom(
                ReminderViewModel::class.java
            )
        ) {
            return ReminderViewModel(
                repository = repository,
                carId = carId
            ) as T
        }

        throw IllegalArgumentException(
            "Неизвестный класс ViewModel"
        )
    }
}
