
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

import com.example.autolog.data.repository.StatisticsRepository

class StatisticsViewModelFactory(
    private val repository: StatisticsRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (
            modelClass.isAssignableFrom(
                StatisticsViewModel::class.java
            )
        ) {

            return StatisticsViewModel(
                repository = repository
            ) as T
        }

        throw IllegalArgumentException(
            "Неизвестный класс ViewModel"
        )
    }
}
