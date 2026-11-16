
package com.example.autolog.data.repository

import com.example.autolog.data.local.CarDao
import com.example.autolog.data.model.Car
import kotlinx.coroutines.flow.Flow

class CarRepository(
    private val carDao: CarDao
) {

    // Список автомобилей
    val allCars: Flow<List<Car>> = carDao.getAllCars()

    // Добавление автомобиля
    suspend fun insertCar(car: Car): Long {
        return carDao.insertCar(car)
    }

    // Обновление автомобиля
    suspend fun updateCar(car: Car) {
        carDao.updateCar(car)
    }

    // Удаление автомобиля с возвратом результата
    suspend fun deleteCar(car: Car): Int {
        return carDao.deleteCar(car)
    }

    // Поиск автомобиля по ID
    suspend fun getCarById(id: Long): Car? {
        return carDao.getCarById(id)
    }
}
