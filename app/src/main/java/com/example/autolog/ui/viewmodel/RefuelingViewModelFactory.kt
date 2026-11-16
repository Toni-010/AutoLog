
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.autolog.data.repository.RefuelingRepository

class RefuelingViewModelFactory(
    private val repository: RefuelingRepository,
    private val carId: Long
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (modelClass.isAssignableFrom(
                RefuelingViewModel::class.java
            )
        ) {
            return RefuelingViewModel(
                repository = repository,
                carId = carId
            ) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class"
        )
    }
}
