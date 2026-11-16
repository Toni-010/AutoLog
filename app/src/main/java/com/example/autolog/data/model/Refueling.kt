
package com.example.autolog.data.model

import androidx.room.ColumnInfo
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
        Index(value = ["carId"]),

        // Одна заправка в день для одного автомобиля
        Index(
            value = ["carId", "date"],
            unique = true
        )
    ]
)
data class Refueling(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val carId: Long,

    // Дата в формате ГГГГ-ММ-ДД
    val date: String,

    // Количество топлива
    val liters: Double,

    // Цена одного литра
    val pricePerLiter: Double,

    // Пробег во время заправки
    val mileage: Int,

    // Вид топлива
    val fuelType: String,

    // true — полный бак
    // false — частичная заправка
    @ColumnInfo(defaultValue = "0")
    val isFullTank: Boolean = false

) {

    // Общая стоимость заправки
    val totalCost: Double
        get() = liters * pricePerLiter
}
