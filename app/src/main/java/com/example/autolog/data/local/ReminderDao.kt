
package com.example.autolog.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

import com.example.autolog.data.model.Reminder

import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    // Добавление напоминания
    @Insert
    suspend fun insertReminder(
        reminder: Reminder
    ): Long

    // Редактирование напоминания
    @Update
    suspend fun updateReminder(
        reminder: Reminder
    ): Int

    // Удаление напоминания
    @Delete
    suspend fun deleteReminder(
        reminder: Reminder
    ): Int

    // Все напоминания конкретного автомобиля
    @Query(
        """
        SELECT *
        FROM reminders
        WHERE carId = :carId
        ORDER BY
            CASE
                WHEN status = 'DUE' THEN 0
                WHEN status = 'ACTIVE' THEN 1
                ELSE 2
            END,
            targetDate ASC,
            targetMileage ASC,
            id DESC
        """
    )
    fun getRemindersByCar(
        carId: Long
    ): Flow<List<Reminder>>

    // Все напоминания всех автомобилей
    @Query(
        """
        SELECT *
        FROM reminders
        ORDER BY
            CASE
                WHEN status = 'DUE' THEN 0
                WHEN status = 'ACTIVE' THEN 1
                ELSE 2
            END,
            targetDate ASC,
            targetMileage ASC,
            id DESC
        """
    )
    fun getAllReminders(): Flow<List<Reminder>>

    // Получить запись по ID
    @Query(
        """
        SELECT *
        FROM reminders
        WHERE id = :id
        LIMIT 1
        """
    )
    suspend fun getReminderById(
        id: Long
    ): Reminder?

    // Все незавершённые напоминания.
    // Позже их будет проверять ReminderChecker.
    @Query(
        """
        SELECT *
        FROM reminders
        WHERE status IN ('ACTIVE', 'DUE')
        """
    )
    suspend fun getPendingReminders(): List<Reminder>

    // Максимум 50 активных напоминаний
    // по всему приложению.
    @Query(
        """
        SELECT COUNT(*)
        FROM reminders
        WHERE status IN ('ACTIVE', 'DUE')
        """
    )
    suspend fun getActiveReminderCount(): Int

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


    // Получить актуальный пробег автомобиля.
    @Query(
        """
    SELECT mileage
    FROM cars
    WHERE id = :carId
    LIMIT 1
    """
    )
    suspend fun getCarMileage(
        carId: Long
    ): Int?


    // Перевести напоминание в DUE.
//
// Одновременно очищаем дату откладывания,
// поскольку отсрочка уже закончилась.
    @Query(
        """
    UPDATE reminders
    SET status = 'DUE',
        snoozedUntilDate = NULL
    WHERE id = :reminderId
      AND status = 'ACTIVE'
    """
    )
    suspend fun markAsDue(
        reminderId: Long
    ): Int


    // Зафиксировать отправку уведомления.
//
// Условие notificationSent = 0 позволяет
// только одному проверяющему процессу
// получить право отправить уведомление.
    @Query(
        """
    UPDATE reminders
    SET notificationSent = 1
    WHERE id = :reminderId
      AND status = 'DUE'
      AND notificationSent = 0
    """
    )
    suspend fun claimNotification(
        reminderId: Long
    ): Int

    // Если Android не смог показать уведомление,
// разрешаем следующую попытку.
    @Query(
        """
    UPDATE reminders
    SET notificationSent = 0
    WHERE id = :reminderId
      AND status = 'DUE'
      AND notificationSent = 1
    """
    )
    suspend fun releaseNotification(
        reminderId: Long
    ): Int


    @Query(
        """
    SELECT brand || ' ' || model
    FROM cars
    WHERE id = :carId
    LIMIT 1
    """
    )
    suspend fun getCarName(
        carId: Long
    ): String?


}
