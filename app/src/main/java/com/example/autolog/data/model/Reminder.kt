
package com.example.autolog.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Допустимые значения conditionType:
// DATE    - напоминание по дате
// MILEAGE - напоминание по пробегу

// Допустимые значения repeatType:
// ONCE         - однократно
// EVERY_KM     - каждые N километров
// EVERY_MONTHS - каждые N месяцев

// Допустимые значения status:
// ACTIVE    - ожидает наступления условия
// DUE       - срок наступил, требуется выполнение
// COMPLETED - напоминание выполнено

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = Car::class,
            parentColumns = ["id"],
            childColumns = ["carId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["carId"])
    ]
)
data class Reminder(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Автомобиль, к которому относится напоминание
    val carId: Long,

    // Замена масла, страховка и т.д.
    val category: String,

    // Собственный текст пользователя
    val message: String,

    // DATE или MILEAGE
    val conditionType: String,

    // Дата срабатывания (для DATE)
    val targetDate: String? = null,

    // Пробег срабатывания (для MILEAGE)
    val targetMileage: Int? = null,

    // ONCE, EVERY_KM или EVERY_MONTHS
    val repeatType: String = "ONCE",

    // Например, 10000 км или 6 месяцев.
    // Для ONCE значение null.
    val repeatInterval: Int? = null,

    // ACTIVE, DUE, COMPLETED
    val status: String = "ACTIVE",

    // Отправлено ли системное уведомление
    // для текущего цикла напоминания.
    val notificationSent: Boolean = false,

    // До какой даты пользователь отложил напоминание.
    // null - напоминание не отложено.
    val snoozedUntilDate: String? = null
)
