
package com.example.autolog.data.repository

import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.util.Log

import com.example.autolog.data.model.MapPlace

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

import ru.dgis.sdk.Context
import ru.dgis.sdk.Meter
import ru.dgis.sdk.coordinates.GeoPoint
import ru.dgis.sdk.directory.DirectoryObject
import ru.dgis.sdk.directory.ObjectType
import ru.dgis.sdk.directory.SearchManager
import ru.dgis.sdk.directory.SearchQueryBuilder
import ru.dgis.sdk.directory.SortingType
import ru.dgis.sdk.geometry.PointGeometry
import ru.dgis.sdk.map.Marker
import ru.dgis.sdk.map.MarkerOptions

import java.util.Locale
import kotlin.coroutines.resume

/**
 * Репозиторий поиска организаций AutoLog.
 *
 * Выполняет:
 * - определение города по GPS;
 * - географический поиск через 2ГИС;
 * - получение адресов и координат;
 * - вычисление расстояний;
 * - сортировку по расстоянию;
 * - создание маркеров карты.
 */
class MapSearchRepository(
    sdkContext: Context,
    androidContext: android.content.Context
) {

    private val applicationContext =
        androidContext.applicationContext

    private val searchManager =
        SearchManager.createOnlineManager(sdkContext)

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate
    )

    companion object {

        private const val TAG = "AutoLogMaps"

        // Первый тест географического поиска.
        // Для поиска от точки используем
        // радиус не более 2000 метров.
        private const val SEARCH_RADIUS = 2000f

        private const val RESULT_LIMIT = 10
    }

    /**
     * Закрытие репозитория.
     */
    fun close() {
        scope.cancel()
    }

    /**
     * Поиск организаций рядом с пользователем.
     *
     * @param latitude широта пользователя
     * @param longitude долгота пользователя
     * @param searchText "АЗС" или "Автосервис"
     * @param onResult найденные организации
     * @param onError сообщение об ошибке
     */
    fun searchNearby(
        latitude: Double,
        longitude: Double,
        searchText: String,
        onResult: (List<MapPlace>) -> Unit,
        onError: (String) -> Unit
    ) {

        // ====================================
        // Проверка GPS-координат
        // ====================================

        if (
            !latitude.isFinite() ||
            !longitude.isFinite() ||
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
        ) {

            onError(
                "Некорректные GPS-координаты"
            )

            return
        }

        scope.launch {

            try {

                Log.d(
                    TAG,
                    "GPS: $latitude, $longitude"
                )

                // =================================
                // Определение города по GPS
                // =================================

                Log.d(
                    TAG,
                    "Определяем город по GPS..."
                )

                val city = withTimeoutOrNull(12000L) {

                    resolveCity(
                        latitude = latitude,
                        longitude = longitude
                    )
                }

                if (city.isNullOrBlank()) {

                    Log.e(
                        TAG,
                        "Не удалось определить город"
                    )

                    onError(
                        "Не удалось определить город " +
                                "по GPS."
                    )

                    return@launch
                }

                Log.d(
                    TAG,
                    "Определён город: $city"
                )

                // =================================
                // Центр географического поиска
                // =================================

                val userPoint = GeoPoint(
                    latitude = latitude,
                    longitude = longitude
                )

                val queryText =
                    "$searchText $city"

                Log.d(
                    TAG,
                    "Географический поиск: $queryText"
                )

                Log.d(
                    TAG,
                    "Центр: $latitude, $longitude"
                )

                Log.d(
                    TAG,
                    "Радиус: $SEARCH_RADIUS метров"
                )

                // =================================
                // Формирование запроса 2ГИС
                // =================================

                val query = SearchQueryBuilder()
                    .setQueryText(queryText)
                    .setAllowedResultTypes(
                        listOf(ObjectType.BRANCH)
                    )
                    .setRestrictionGeometry(
                        PointGeometry(userPoint)
                    )
                    .setRadius(
                        Meter(SEARCH_RADIUS)
                    )
                    .setSortingType(
                        SortingType.BY_DISTANCE
                    )
                    .setPageSize(RESULT_LIMIT)
                    .build()

                // =================================
                // Отправка запроса
                // =================================

                val searchFuture =
                    searchManager.search(query)

                searchFuture.onResult { result ->

                    try {

                        val objects =
                            result.firstPage?.items
                                ?: emptyList()

                        // Преобразуем объекты,
                        // оставляя только записи
                        // с доступными координатами.
                        val places = objects
                            .mapNotNull { item ->

                                convertToMapPlace(
                                    item = item,
                                    userLatitude = latitude,
                                    userLongitude = longitude
                                )
                            }
                            .filter { place ->

                                // Дополнительно
                                // проверяем расстояние
                                // на стороне приложения.
                                place.distanceMeters <=
                                        SEARCH_RADIUS
                            }
                            .sortedBy { place ->

                                place.distanceMeters
                            }
                            .take(RESULT_LIMIT)

                        Log.d(
                            TAG,
                            "Получено объектов: " +
                                    "${objects.size}"
                        )

                        Log.d(
                            TAG,
                            "В пределах радиуса: " +
                                    "${places.size}"
                        )

                        places.forEachIndexed {
                                index, place ->

                            Log.d(
                                TAG,
                                "${index + 1}. " +
                                        "${place.name} | " +
                                        "${place.address} | " +
                                        "${place.distanceText}"
                            )
                        }

                        onResult(places)

                    } catch (e: Exception) {

                        Log.e(
                            TAG,
                            "Ошибка обработки результатов",
                            e
                        )

                        onError(
                            e.message
                                ?: "Ошибка обработки поиска"
                        )
                    }
                }

                searchFuture.onError { error ->

                    Log.e(
                        TAG,
                        "Ошибка географического " +
                                "поиска: $error"
                    )

                    onError(
                        error.toString()
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Log.e(
                    TAG,
                    "Ошибка поиска организаций",
                    e
                )

                onError(
                    e.message ?: "Неизвестная ошибка"
                )
            }
        }
    }

    /**
     * Определение города по координатам.
     *
     * Android 13 и новее:
     * асинхронный Geocoder.
     *
     * Android 12 и старше:
     * Geocoder в IO-потоке.
     */
    private suspend fun resolveCity(
        latitude: Double,
        longitude: Double
    ): String? {

        val geocoder = Geocoder(
            applicationContext,
            Locale("ru", "RU")
        )

        val addresses: List<Address> =
            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU
            ) {

                suspendCancellableCoroutine {
                        continuation ->

                    geocoder.getFromLocation(
                        latitude,
                        longitude,
                        5,
                        object : Geocoder.GeocodeListener {

                            override fun onGeocode(
                                addresses: List<Address>
                            ) {

                                if (continuation.isActive) {

                                    continuation.resume(
                                        addresses
                                    )
                                }
                            }

                            override fun onError(
                                errorMessage: String?
                            ) {

                                Log.e(
                                    TAG,
                                    "Ошибка Geocoder: " +
                                            errorMessage
                                )

                                if (continuation.isActive) {

                                    continuation.resume(
                                        emptyList()
                                    )
                                }
                            }
                        }
                    )
                }

            } else {

                withContext(Dispatchers.IO) {

                    @Suppress("DEPRECATION")
                    val result =
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            5
                        )

                    result ?: emptyList()
                }
            }

        if (addresses.isEmpty()) {
            return null
        }

        // Название города имеет приоритет
        // перед административным районом.
        return addresses
            .firstNotNullOfOrNull { address ->

                address.locality
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            ?: addresses.firstNotNullOfOrNull { address ->

                address.subAdminArea
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
    }

    /**
     * Преобразование объекта 2ГИС
     * в модель MapPlace.
     */
    private fun convertToMapPlace(
        item: DirectoryObject,
        userLatitude: Double,
        userLongitude: Double
    ): MapPlace? {

        // Используем готовую позицию SDK.
        // GeoPointWithElevation вручную
        // создавать не требуется.
        val position = item.markerPosition
            ?: return null

        val placeLatitude =
            position.latitude.value

        val placeLongitude =
            position.longitude.value

        // ====================================
        // Расстояние по прямой
        // ====================================

        val distanceResults = FloatArray(1)

        Location.distanceBetween(
            userLatitude,
            userLongitude,
            placeLatitude,
            placeLongitude,
            distanceResults
        )

        val distanceMeters =
            distanceResults[0]

        // ====================================
        // Маркер организации
        // ====================================

        val marker = Marker(
            MarkerOptions(
                position = position,
                icon = null,
                text = item.title
            )
        )

        return MapPlace(
            name = item.title,
            address = formatAddress(item),
            latitude = placeLatitude,
            longitude = placeLongitude,
            distanceMeters = distanceMeters,
            marker = marker
        )
    }

    /**
     * Получение адреса организации.
     */
    private fun formatAddress(
        item: DirectoryObject
    ): String {

        val address = item.address
            ?: return "Адрес не указан"

        val locality = address.drillDown
            .lastOrNull { part ->

                part.type == "city" ||
                        part.type == "settlement"
            }
            ?.name

        val streetParts = address.components.mapNotNull {
                component ->

            val street = component.asStreetAddress

            when {

                street != null -> {

                    listOf(
                        street.street,
                        street.number
                    )
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                }

                component.asNumber != null -> {

                    component.asNumber?.number
                }

                component.asLocation != null -> {

                    component.asLocation?.comment
                }

                else -> null
            }
        }

        return (
                listOfNotNull(locality) + streetParts
                )
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { "Адрес не указан" }
    }
}
