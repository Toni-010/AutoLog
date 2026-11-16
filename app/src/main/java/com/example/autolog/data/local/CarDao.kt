
package com.example.autolog.data.local

import androidx.room.*
import com.example.autolog.data.model.Car
import kotlinx.coroutines.flow.Flow

@Dao
interface CarDao {

    // Добавить автомобиль
    @Insert
    suspend fun insertCar(car: Car): Long

    // Изменить данные автомобиля
    @Update
    suspend fun updateCar(car: Car)

    // Удалить автомобиль
    @Delete
    suspend fun deleteCar(car: Car): Int

    // Получить список всех автомобилей
    @Query("SELECT * FROM cars ORDER BY id DESC")
    fun getAllCars(): Flow<List<Car>>

    // Найти автомобиль по его ID
    @Query("SELECT * FROM cars WHERE id = :carId")
    suspend fun getCarById(carId: Long): Car?
}
