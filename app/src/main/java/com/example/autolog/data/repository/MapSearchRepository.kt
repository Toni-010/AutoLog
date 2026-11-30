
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
import ru.dgis.sdk.directory.DirectoryObject
import ru.dgis.sdk.directory.ObjectType
import ru.dgis.sdk.directory.SearchManager
import ru.dgis.sdk.directory.SearchQueryBuilder
import ru.dgis.sdk.map.Marker
import ru.dgis.sdk.map.MarkerOptions

import java.util.Locale
import kotlin.coroutines.resume

/**
 * Репозиторий поиска организаций AutoLog.
 *
 * Возможности:
 * 1. Определение города по GPS.
 * 2. Поиск организаций через 2ГИС.
 * 3. Получение адресов и координат.
 * 4. Расчёт расстояний по прямой.
 * 5. Сортировка результатов.
 * 6. Создание маркеров для карты.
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

    /**
     * Освобождение задач при закрытии экрана.
     */
    fun close() {
        scope.cancel()
    }

    /**
     * Поиск АЗС или автосервисов
     * по текущему местоположению.
     */
    fun searchNearby(
        latitude: Double,
        longitude: Double,
        searchText: String,
        onResult: (List<MapPlace>) -> Unit,
        onError: (String) -> Unit
    ) {

        // Проверяем координаты.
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
                    "AutoLogMaps",
                    "GPS: $latitude, $longitude"
                )

                // =================================
                // Определяем город
                // =================================

                Log.d(
                    "AutoLogMaps",
                    "Определяем город по GPS..."
                )

                val city = withTimeoutOrNull(12000L) {

                    resolveCity(
                        latitude,
                        longitude
                    )
                }

                if (city.isNullOrBlank()) {

                    Log.e(
                        "AutoLogMaps",
                        "Не удалось определить город"
                    )

                    onError(
                        "Не удалось определить город " +
                                "по GPS. Проверьте интернет " +
                                "и попробуйте ещё раз."
                    )

                    return@launch
                }

                Log.d(
                    "AutoLogMaps",
                    "Определён город: $city"
                )

                // =================================
                // Формируем поисковый запрос
                // =================================

                val queryText =
                    "$searchText $city"

                Log.d(
                    "AutoLogMaps",
                    "Начат поиск: $queryText"
                )

                // Используем параметры,
                // которые уже прошли проверку.
                val query = SearchQueryBuilder()
                    .setQueryText(queryText)
                    .setAllowedResultTypes(
                        listOf(ObjectType.BRANCH)
                    )
                    .setPageSize(10)
                    .build()

                // =================================
                // Поиск через 2ГИС
                // =================================

                val searchFuture =
                    searchManager.search(query)

                searchFuture.onResult { result ->

                    try {

                        val objects =
                            result.firstPage?.items
                                ?: emptyList()

                        val places = objects
                            .mapNotNull { item ->

                                convertToMapPlace(
                                    item = item,
                                    userLatitude = latitude,
                                    userLongitude = longitude
                                )
                            }
                            .sortedBy { place ->

                                place.distanceMeters
                            }

                        Log.d(
                            "AutoLogMaps",
                            "Получено объектов: " +
                                    "${objects.size}"
                        )

                        Log.d(
                            "AutoLogMaps",
                            "Объектов с координатами: " +
                                    "${places.size}"
                        )

                        places.forEachIndexed {
                                index, place ->

                            Log.d(
                                "AutoLogMaps",
                                "${index + 1}. " +
                                        "${place.name} | " +
                                        "${place.address} | " +
                                        "${place.distanceText}"
                            )
                        }

                        onResult(places)

                    } catch (e: Exception) {

                        Log.e(
                            "AutoLogMaps",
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
                        "AutoLogMaps",
                        "Ошибка поиска 2ГИС: $error"
                    )

                    onError(
                        error.toString()
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Log.e(
                    "AutoLogMaps",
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
     * Обратное геокодирование:
     * GPS-координаты -> название города.
     *
     * Android 13+: асинхронный API.
     * Старые версии: выполнение в IO-потоке.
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
                                    "AutoLogMaps",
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
                    val result = geocoder.getFromLocation(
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

        // Сначала ищем название населённого
        // пункта. Только затем используем
        // административный район.
        val city = addresses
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

        return city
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

        // Получаем координаты из SDK.
        // Отдельно создавать
        // GeoPointWithElevation не нужно.
        val position = item.markerPosition
            ?: return null

        val placeLatitude =
            position.latitude.value

        val placeLongitude =
            position.longitude.value

        // Рассчитываем расстояние
        // от пользователя до организации.
        val distanceResults = FloatArray(1)

        Location.distanceBetween(
            userLatitude,
            userLongitude,
            placeLatitude,
            placeLongitude,
            distanceResults
        )

        // Создаём маркер.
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
            distanceMeters = distanceResults[0],
            marker = marker
        )
    }

    /**
     * Формирование читаемого адреса.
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
