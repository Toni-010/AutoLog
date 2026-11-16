
package com.example.autolog.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

// Таблица автомобилей в базе данных
@Entity(tableName = "cars")
data class Car(

    // Уникальный идентификатор автомобиля
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Марка автомобиля
    val brand: String,

    // Модель автомобиля
    val model: String,

    // Год выпуска
    val year: Int,

    // Государственный номер
    val licensePlate: String,

    // Текущий пробег
    val mileage: Int,

    // Тип топлива
    val fuelType: String
)
