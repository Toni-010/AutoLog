
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.example.autolog.data.model.Refueling
import com.example.autolog.data.repository.RefuelingRepository

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class RefuelingViewModel(
    private val repository: RefuelingRepository,
    private val carId: Long
) : ViewModel() {

    // Получаем заправки конкретного автомобиля из Room.
    // StateFlow автоматически обновляет интерфейс,
    // когда данные в таблице refuelings изменяются.
    val refuelings = repository
        .getRefuelingsByCar(carId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Добавление или редактирование заправки.
    // Repository сам определяет операцию по ID:
    // id = 0 — новая заправка;
    // id != 0 — редактирование.
    suspend fun saveRefueling(refueling: Refueling) {

        // Запрещаем сохранять заправку
        // для другого автомобиля.
        require(refueling.carId == carId) {
            "Заправка относится к другому автомобилю"
        }

        // Ожидаем завершения проверки и сохранения.
        // В Repository проверяются:
        // 1. Дата не в будущем.
        // 2. Не больше одной заправки в день.
        // 3. Пробег относительно соседних записей.
        // 4. Обновление пробега автомобиля при увеличении.
        repository.saveRefueling(refueling)
    }

    // Удаление существующей заправки.
    suspend fun deleteRefueling(refueling: Refueling) {

        // Проверяем принадлежность автомобилю.
        require(refueling.carId == carId) {
            "Заправка относится к другому автомобилю"
        }

        // Дожидаемся удаления записи из Room.
        repository.deleteRefueling(refueling)
    }
}
