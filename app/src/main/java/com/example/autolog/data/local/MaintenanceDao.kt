
package com.example.autolog.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

import com.example.autolog.data.model.Maintenance

import kotlinx.coroutines.flow.Flow

@Dao
interface MaintenanceDao {

    // Добавление записи обслуживания
    @Insert
    suspend fun insertMaintenance(
        maintenance: Maintenance
    ): Long

    // Редактирование записи обслуживания
    @Update
    suspend fun updateMaintenance(
        maintenance: Maintenance
    ): Int

    // Удаление записи обслуживания
    @Delete
    suspend fun deleteMaintenance(
        maintenance: Maintenance
    ): Int

    // История обслуживания автомобиля
    @Query(
        """
        SELECT *
        FROM maintenance_records
        WHERE carId = :carId
        ORDER BY date DESC, id DESC
        """
    )
    fun getMaintenanceByCar(
        carId: Long
    ): Flow<List<Maintenance>>

    // Получение записи по ID
    @Query(
        """
        SELECT *
        FROM maintenance_records
        WHERE id = :id
        LIMIT 1
        """
    )
    suspend fun getMaintenanceById(
        id: Long
    ): Maintenance?

    // Количество записей ТО автомобиля
    @Query(
        """
        SELECT COUNT(*)
        FROM maintenance_records
        WHERE carId = :carId
        """
    )
    suspend fun getMaintenanceCount(
        carId: Long
    ): Int

    // Проверяем существование автомобиля
    @Query(
        """
        SELECT EXISTS(
            SELECT 1
            FROM cars
            WHERE id = :carId
        )
        """
    )
    suspend fun carExists(
        carId: Long
    ): Boolean

    // НОВОЕ:
    // Обновляем пробег автомобиля только в том случае,
    // если пробег при ТО больше текущего.
    //
    // Если новый пробег меньше или равен текущему,
    // запрос не изменит ни одной строки.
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


    // Все записи ТО и ремонтов для статистики.
    @Query(
        """
        SELECT *
        FROM maintenance_records
        ORDER BY date ASC, id ASC
        """
    )
    fun observeAllMaintenanceForStatistics():
            Flow<List<Maintenance>>

}
