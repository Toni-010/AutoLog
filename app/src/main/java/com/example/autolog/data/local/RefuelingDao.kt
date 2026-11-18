
package com.example.autolog.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.autolog.data.model.Refueling
import kotlinx.coroutines.flow.Flow

@Dao
interface RefuelingDao {

    // Добавление заправки
    @Insert
    suspend fun insertRefueling(
        refueling: Refueling
    ): Long

    // Редактирование заправки
    @Update
    suspend fun updateRefueling(
        refueling: Refueling
    ): Int

    // Удаление заправки
    @Delete
    suspend fun deleteRefueling(
        refueling: Refueling
    ): Int

    // История заправок выбранного автомобиля
    @Query(
        """
        SELECT * FROM refuelings
        WHERE carId = :carId
        ORDER BY date DESC, id DESC
        """
    )
    fun getRefuelingsByCar(
        carId: Long
    ): Flow<List<Refueling>>

    // Поиск записи по ID
    @Query(
        "SELECT * FROM refuelings WHERE id = :id"
    )
    suspend fun getRefuelingById(
        id: Long
    ): Refueling?

    // Количество заправок автомобиля
    @Query(
        """
        SELECT COUNT(*) FROM refuelings
        WHERE carId = :carId
        """
    )
    fun getRefuelingCount(
        carId: Long
    ): Flow<Int>

    // Проверка: существует ли заправка на эту дату?
    // excludeId нужен при редактировании,
    // чтобы не считать саму запись дубликатом.
    @Query(
        """
        SELECT * FROM refuelings
        WHERE carId = :carId
          AND date = :date
          AND id != :excludeId
        LIMIT 1
        """
    )
    suspend fun findRefuelingOnDate(
        carId: Long,
        date: String,
        excludeId: Long
    ): Refueling?

    // Предыдущая заправка относительно указанной даты
    @Query(
        """
        SELECT * FROM refuelings
        WHERE carId = :carId
          AND date < :date
          AND id != :excludeId
        ORDER BY date DESC
        LIMIT 1
        """
    )
    suspend fun findPreviousRefueling(
        carId: Long,
        date: String,
        excludeId: Long
    ): Refueling?

    // Следующая заправка относительно указанной даты
    @Query(
        """
        SELECT * FROM refuelings
        WHERE carId = :carId
          AND date > :date
          AND id != :excludeId
        ORDER BY date ASC
        LIMIT 1
        """
    )
    suspend fun findNextRefueling(
        carId: Long,
        date: String,
        excludeId: Long
    ): Refueling?

    // Получение актуального пробега автомобиля
    @Query(
        """
        SELECT mileage FROM cars
        WHERE id = :carId
        """
    )
    suspend fun getCarMileage(
        carId: Long
    ): Int?

    // Увеличиваем пробег автомобиля,
    // если пробег заправки больше текущего
    @Query(
        """
        UPDATE cars
        SET mileage = :newMileage
        WHERE id = :carId
          AND mileage < :newMileage
        """
    )
    suspend fun increaseCarMileage(
        carId: Long,
        newMileage: Int
    ): Int


    // Все заправки всех автомобилей для статистики.
    //
    // Flow автоматически передаёт обновлённый
    // список, когда данные в Room меняются.
    @Query(
        """
        SELECT *
        FROM refuelings
        ORDER BY date ASC, id ASC
        """
    )
    fun observeAllRefuelingsForStatistics():
            Flow<List<Refueling>>

}
