
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.example.autolog.data.model.Refueling
import com.example.autolog.data.repository.RefuelingRepository
import com.example.autolog.domain.calculator.FuelConsumptionCalculator

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class RefuelingViewModel(
    private val repository: RefuelingRepository,
    private val carId: Long
) : ViewModel() {

    // Все заправки выбранного автомобиля.
    // Room автоматически сообщает об их изменениях.
    val refuelings = repository
        .getRefuelingsByCar(carId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // НОВОЕ: автоматический расчёт расхода топлива.
    // Каждый раз, когда Room сообщает об изменении
    // списка заправок, запускаем калькулятор.
    val fuelConsumption = refuelings
        .map { refuelingList ->

            FuelConsumptionCalculator.calculate(
                refuelingList
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),

            // Пока Room не загрузила историю,
            // расчёт выполняем для пустого списка.
            initialValue = FuelConsumptionCalculator.calculate(
                emptyList()
            )
        )

    // Добавление или редактирование заправки.
    suspend fun saveRefueling(refueling: Refueling) {

        require(refueling.carId == carId) {
            "Заправка относится к другому автомобилю"
        }

        // Repository проверит дату, уникальность,
        // соседние пробеги и сохранит данные.
        repository.saveRefueling(refueling)
    }

    // Удаление заправки с ожиданием результата.
    suspend fun deleteRefueling(refueling: Refueling) {

        require(refueling.carId == carId) {
            "Заправка относится к другому автомобилю"
        }

        repository.deleteRefueling(refueling)
    }
}
