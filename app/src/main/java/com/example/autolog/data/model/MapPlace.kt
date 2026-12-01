
package com.example.autolog.data.model

import java.util.Locale

/**
 * Организация, найденная через справочник 2ГИС.
 *
 * Содержит:
 * - название;
 * - адрес;
 * - координаты;
 * - расстояние до пользователя по прямой.
 */
data class MapPlace(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Float
) {

    /**
     * Расстояние в удобном для пользователя виде.
     *
     * Меньше 1000 м — показываем метры.
     * От 1000 м — километры.
     */
    val distanceText: String
        get() = if (distanceMeters < 1000f) {

            "${distanceMeters.toInt()} м"

        } else {

            String.format(
                Locale("ru", "RU"),
                "%.1f км",
                distanceMeters / 1000f
            )
        }
}
