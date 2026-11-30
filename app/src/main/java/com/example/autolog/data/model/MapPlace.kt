
package com.example.autolog.data.model

import ru.dgis.sdk.map.Marker
import java.util.Locale

/**
 * Найденная организация на карте.
 */
data class MapPlace(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Float,
    val marker: Marker? = null
) {

    /**
     * Расстояние от пользователя по прямой.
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
