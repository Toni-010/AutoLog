
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.autolog.data.model.Car
import com.example.autolog.data.repository.CarRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CarViewModel(
    private val repository: CarRepository
) : ViewModel() {

    // Список автомобилей из базы данных
    val cars: StateFlow<List<Car>> =
        repository.allCars.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Добавление нового автомобиля
    fun addCar(car: Car) {
        viewModelScope.launch {
            repository.insertCar(car)
        }
    }

    // Изменение автомобиля
    fun updateCar(car: Car) {
        viewModelScope.launch {
            repository.updateCar(car)
        }
    }


    // Сохраняем новый автомобиль или обновляем существующий.
// Функция завершится после выполнения операции Room.
    suspend fun saveCar(car: Car) {
        if (car.id == 0L) {
            repository.insertCar(car)
        } else {
            repository.updateCar(car)
        }
    }



    // Удаление с ожиданием результата Room
    suspend fun deleteCarAwait(car: Car) {

        val deletedCount = repository.deleteCar(car)

        // Если Room не удалил ни одной записи
        if (deletedCount == 0) {
            throw IllegalStateException(
                "Автомобиль не найден в базе данных"
            )
        }
    }

}
