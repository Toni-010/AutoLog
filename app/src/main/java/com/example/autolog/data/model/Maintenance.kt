
package com.example.autolog.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "maintenance_records",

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
data class Maintenance(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Автомобиль, для которого выполнены работы
    val carId: Long,

    // Дата выполнения работ: ГГГГ-ММ-ДД
    val date: String,

    // Тип обслуживания или ремонта
    val category: String,

    // Пробег автомобиля на момент работ
    val mileage: Int,

    // Стоимость работ в рублях
    val cost: Double,

    // Название СТО или сервиса
    val serviceName: String,

    // Дополнительный комментарий
    val comment: String = ""
)
