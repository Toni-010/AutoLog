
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
import kotlinx.coroutines.withTimeout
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

import java.util.Locale

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.cos

/**
 * Репозиторий географического поиска AutoLog.
 *
 * Функции:
 * 1. Определение города по GPS.
 * 2. Поиск АЗС и автосервисов через 2ГИС.
 * 3. Расширение области поиска по сетке.
 * 4. Исключение повторяющихся организаций.
 * 5. Расчёт расстояний.
 * 6. Выбор до 10 ближайших из найденных.
 *
 * Собственные маркеры не создаются.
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

        private const val RESULT_LIMIT = 10

        // Проверенный радиус запроса.
        private const val QUERY_RADIUS_METERS = 2000f

        // Шаг между центрами запросов.
        private const val GRID_STEP_METERS = 2000.0

        // 0 — центральная точка.
        // 1 — сетка 3x3.
        // 2 — сетка 5x5.
        private const val MAX_GRID_RING = 2

        // Проверенное значение.
        private const val PAGE_SIZE = 10

        // Ограничение ожидания одного запроса.
        private const val QUERY_TIMEOUT_MS = 12000L
    }

    /**
     * Отменяет незавершённые операции.
     */
    fun close() {
        scope.cancel()
    }

    /**
     * Поиск организаций относительно GPS.
     *
     * Обработчики результата вызываются
     * на главном потоке.
     */
    fun searchNearby(
        latitude: Double,
        longitude: Double,
        searchText: String,
        onResult: (List<MapPlace>) -> Unit,
        onError: (String) -> Unit
    ) {

        // ====================================
        // Проверяем координаты
        // ====================================

        if (
            !latitude.isFinite() ||
            !longitude.isFinite() ||
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
        ) {

            onError("Некорректные GPS-координаты")
            return
        }

        scope.launch {

            try {

                Log.d(
                    TAG,
                    "GPS: $latitude, $longitude"
                )

                // =================================
                // Определяем город
                // =================================

                val city = withTimeoutOrNull(12000L) {

                    resolveCity(
                        latitude = latitude,
                        longitude = longitude
                    )
                }

                if (city.isNullOrBlank()) {

                    onError(
                        "Не удалось определить город по GPS"
                    )

                    return@launch
                }

                Log.d(
                    TAG,
                    "Определён город: $city"
                )

                val queryText = "$searchText $city"

                Log.d(
                    TAG,
                    "Поиск ближайших: $queryText"
                )

                // =================================
                // Накопление уникальных организаций
                // =================================

                val uniquePlaces =
                    linkedMapOf<String, MapPlace>()

                var successfulQueries = 0

                var failedQueries = 0

                var stoppedEarly = false

                // =================================
                // Расширяем поиск по кольцам
                // =================================

                for (ring in 0..MAX_GRID_RING) {

                    Log.d(
                        TAG,
                        "Проверяем кольцо сетки: $ring"
                    )

                    val centers = buildRingCenters(
                        latitude = latitude,
                        longitude = longitude,
                        ring = ring
                    )

                    var ringHasErrors = false

                    for (center in centers) {

                        try {

                            val objects =
                                withTimeout(
                                    QUERY_TIMEOUT_MS
                                ) {

                                    searchAtPoint(
                                        queryText = queryText,
                                        centerLatitude = center.first,
                                        centerLongitude = center.second
                                    )
                                }

                            successfulQueries++

                            // Каждая запись преобразуется
                            // в MapPlace.
                            objects.forEach { item ->

                                val place =
                                    convertToMapPlace(
                                        item = item,
                                        userLatitude = latitude,
                                        userLongitude = longitude
                                    ) ?: return@forEach

                                // Предпочитаем ID справочника.
                                // Если ID нет, используем
                                // данные организации.
                                val key =
                                    item.id?.toString()
                                        ?: (
                                                "${place.name}|" +
                                                        "${place.address}|" +
                                                        "${place.latitude}|" +
                                                        "${place.longitude}"
                                                )

                                if (
                                    !uniquePlaces.containsKey(key)
                                ) {

                                    uniquePlaces[key] = place
                                }
                            }

                        } catch (e: CancellationException) {

                            throw e

                        } catch (e: Exception) {

                            failedQueries++

                            ringHasErrors = true

                            Log.e(
                                TAG,
                                "Ошибка центра поиска " +
                                        "${center.first}, " +
                                        "${center.second}",
                                e
                            )
                        }
                    }

                    // =================================
                    // Проверяем собранные результаты
                    // =================================

                    val sortedPlaces =
                        uniquePlaces.values
                            .sortedBy {
                                it.distanceMeters
                            }

                    // Приблизительно гарантированная
                    // геометрическая область покрытия
                    // при успешных запросах.
                    val coverageRadius =
                        if (ring == 0) {

                            QUERY_RADIUS_METERS

                        } else {

                            (
                                    (2 * ring + 1) *
                                            GRID_STEP_METERS / 2.0
                                    ).toFloat()
                        }

                    Log.d(
                        TAG,
                        "Кольцо $ring завершено"
                    )

                    Log.d(
                        TAG,
                        "Уникальных организаций: " +
                                "${sortedPlaces.size}"
                    )

                    if (!ringHasErrors && failedQueries == 0) {

                        Log.d(
                            TAG,
                            "Геометрическая область " +
                                    "покрытия: " +
                                    "${coverageRadius.toInt()} м"
                        )
                    }

                    // Если десятая найденная
                    // организация находится внутри
                    // обследованной области,
                    // дальше расширяться не требуется.
                    //
                    // Важно: это условие не устраняет
                    // ограничение первой страницы
                    // поисковых результатов.
                    if (
                        failedQueries == 0 &&
                        sortedPlaces.size >= RESULT_LIMIT
                    ) {

                        val tenthDistance =
                            sortedPlaces[
                                RESULT_LIMIT - 1
                            ].distanceMeters

                        if (
                            tenthDistance <= coverageRadius
                        ) {

                            Log.d(
                                TAG,
                                "Достаточно результатов. " +
                                        "10-я организация: " +
                                        "$tenthDistance м"
                            )

                            stoppedEarly = true

                            break
                        }
                    }
                }

                // =================================
                // Формируем итоговый список
                // =================================

                if (successfulQueries == 0) {

                    onError(
                        "Не удалось выполнить " +
                                "географический поиск 2ГИС"
                    )

                    return@launch
                }

                val finalPlaces =
                    uniquePlaces.values
                        .sortedBy {
                            it.distanceMeters
                        }
                        .take(RESULT_LIMIT)

                Log.d(
                    TAG,
                    "=========================="
                )

                Log.d(
                    TAG,
                    "Поиск завершён"
                )

                Log.d(
                    TAG,
                    "Всего уникальных объектов: " +
                            "${uniquePlaces.size}"
                )

                Log.d(
                    TAG,
                    "Выбрано ближайших: " +
                            "${finalPlaces.size}"
                )

                if (failedQueries > 0) {

                    Log.w(
                        TAG,
                        "Часть запросов завершилась " +
                                "ошибкой: $failedQueries"
                    )
                }

                if (!stoppedEarly) {

                    Log.d(
                        TAG,
                        "Достигнут предел области поиска"
                    )
                }

                finalPlaces.forEachIndexed {
                        index, place ->

                    Log.d(
                        TAG,
                        "${index + 1}. " +
                                "${place.name} | " +
                                "${place.address} | " +
                                "${place.distanceText}"
                    )
                }

                onResult(finalPlaces)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Log.e(
                    TAG,
                    "Общая ошибка поиска",
                    e
                )

                onError(
                    e.message ?: "Неизвестная ошибка"
                )
            }
        }
    }

    /**
     * Формирование центров одного кольца.
     */
    private fun buildRingCenters(
        latitude: Double,
        longitude: Double,
        ring: Int
    ): List<Pair<Double, Double>> {

        if (ring == 0) {

            return listOf(
                latitude to longitude
            )
        }

        val centers =
            mutableListOf<Pair<Double, Double>>()

        // Приблизительное количество метров
        // в одном градусе широты и долготы.
        val metersPerDegreeLatitude = 111320.0

        val metersPerDegreeLongitude =
            111320.0 *
                    cos(Math.toRadians(latitude))

        if (
            abs(metersPerDegreeLongitude) < 1000.0
        ) {

            throw IllegalStateException(
                "Поиск по сетке недоступен " +
                        "на данной широте"
            )
        }

        for (x in -ring..ring) {

            for (y in -ring..ring) {

                // Берём только внешний контур.
                if (
                    maxOf(abs(x), abs(y)) != ring
                ) {
                    continue
                }

                val northOffset =
                    y * GRID_STEP_METERS

                val eastOffset =
                    x * GRID_STEP_METERS

                val newLatitude =
                    latitude +
                            northOffset /
                            metersPerDegreeLatitude

                val newLongitude =
                    longitude +
                            eastOffset /
                            metersPerDegreeLongitude

                if (
                    newLatitude in -90.0..90.0 &&
                    newLongitude in -180.0..180.0
                ) {

                    centers.add(
                        newLatitude to newLongitude
                    )
                }
            }
        }

        return centers
    }

    /**
     * Поиск в одной окружности.
     *
     * Используем только первую страницу
     * и PAGE_SIZE = 10, поскольку именно
     * такая конфигурация прошла проверку.
     */
    private suspend fun searchAtPoint(
        queryText: String,
        centerLatitude: Double,
        centerLongitude: Double
    ): List<DirectoryObject> {

        val point = GeoPoint(
            latitude = centerLatitude,
            longitude = centerLongitude
        )

        val query = SearchQueryBuilder()
            .setQueryText(queryText)
            .setAllowedResultTypes(
                listOf(ObjectType.BRANCH)
            )
            .setRestrictionGeometry(
                PointGeometry(point)
            )
            .setRadius(
                Meter(QUERY_RADIUS_METERS)
            )
            .setSortingType(
                SortingType.BY_DISTANCE
            )
            .setPageSize(PAGE_SIZE)
            .build()

        val objects =
            suspendCancellableCoroutine<List<DirectoryObject>> {
                    continuation ->

                val future =
                    searchManager.search(query)

                future.onResult { result ->

                    if (continuation.isActive) {

                        continuation.resume(
                            result.firstPage?.items
                                ?: emptyList()
                        )
                    }
                }

                future.onError { error ->

                    if (continuation.isActive) {

                        continuation.resumeWithException(
                            IllegalStateException(
                                error.toString()
                            )
                        )
                    }
                }
            }

        Log.d(
            TAG,
            "Центр $centerLatitude, " +
                    "$centerLongitude: " +
                    "${objects.size} объектов"
        )

        return objects
    }

    /**
     * Обратное геокодирование:
     * GPS-координаты -> город.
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

        return addresses
            .firstNotNullOfOrNull { address ->

                address.locality
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            ?: addresses.firstNotNullOfOrNull {
                    address ->

                address.subAdminArea
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
    }

    /**
     * Преобразование объекта 2ГИС
     * в модель организации.
     *
     * Собственные маркеры здесь
     * больше не создаются.
     */
    private fun convertToMapPlace(
        item: DirectoryObject,
        userLatitude: Double,
        userLongitude: Double
    ): MapPlace? {

        val position =
            item.markerPosition ?: return null

        val placeLatitude =
            position.latitude.value

        val placeLongitude =
            position.longitude.value

        // Вычисляем расстояние по прямой.
        val distances = FloatArray(1)

        Location.distanceBetween(
            userLatitude,
            userLongitude,
            placeLatitude,
            placeLongitude,
            distances
        )

        return MapPlace(
            name = item.title,
            address = formatAddress(item),
            latitude = placeLatitude,
            longitude = placeLongitude,
            distanceMeters = distances[0]
        )
    }

    /**
     * Формирование адреса организации.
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
