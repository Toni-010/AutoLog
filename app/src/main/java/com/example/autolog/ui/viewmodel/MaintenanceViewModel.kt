
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.repository.MaintenanceRepository

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class MaintenanceViewModel(
    private val repository: MaintenanceRepository,
    private val carId: Long
) : ViewModel() {

    // Все записи ТО выбранного автомобиля.
    val maintenanceRecords = repository
        .getMaintenanceByCar(carId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Общая сумма затрат на обслуживание.
    val totalExpenses = maintenanceRecords
        .map { records ->
            records.sumOf { it.cost }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0.0
        )

    // Добавление или изменение записи.
    suspend fun saveMaintenance(
        maintenance: Maintenance
    ) {

        require(maintenance.carId == carId) {
            "Запись относится к другому автомобилю"
        }

        repository.saveMaintenance(maintenance)
    }

    // Удаление с ожиданием результата.
    suspend fun deleteMaintenance(
        maintenance: Maintenance
    ) {

        require(maintenance.carId == carId) {
            "Запись относится к другому автомобилю"
        }

        repository.deleteMaintenance(maintenance)
    }
}
