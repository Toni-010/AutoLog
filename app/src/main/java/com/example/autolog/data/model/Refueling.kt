
package com.example.autolog.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "refuelings",

    foreignKeys = [
        ForeignKey(
            entity = Car::class,
            parentColumns = ["id"],
            childColumns = ["carId"],
            onDelete = ForeignKey.CASCADE
        )
    ],

    indices = [
        // Быстрый поиск заправок автомобиля
        Index(value = ["carId"]),

        // Только одна заправка в день на автомобиль
        Index(
            value = ["carId", "date"],
            unique = true
        )
    ]
)
data class Refueling(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Автомобиль, которому принадлежит запись
    val carId: Long,

    // Дата в формате ГГГГ-ММ-ДД
    val date: String,

    // Объём топлива
    val liters: Double,

    // Цена за литр
    val pricePerLiter: Double,

    // Пробег на момент заправки
    val mileage: Int,

    // Тип топлива
    val fuelType: String
) {

    // Рассчитываем стоимость автоматически
    val totalCost: Double
        get() = liters * pricePerLiter
}
