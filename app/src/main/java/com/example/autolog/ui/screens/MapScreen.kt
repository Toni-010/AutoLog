
package com.example.autolog.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.util.Log

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

import androidx.core.content.ContextCompat

import com.example.autolog.AutoLogApplication
import com.example.autolog.data.model.MapPlace
import com.example.autolog.data.repository.MapSearchRepository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

import java.util.Locale
import kotlin.coroutines.resume

import ru.dgis.sdk.coordinates.GeoPoint
import ru.dgis.sdk.map.*

/**
 * Проверяет разрешения на геолокацию.
 */
private fun hasLocationPermission(
    context: Context
): Boolean {

    val fineGranted =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    val coarseGranted =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    return fineGranted || coarseGranted
}

/**
 * Получает текущее местоположение Android.
 */
@SuppressLint("MissingPermission")
private suspend fun getDeviceLocation(
    context: Context
): Location? {

    val locationManager =
        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager

    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER
    ).filter { provider ->

        locationManager.isProviderEnabled(provider)
    }

    if (providers.isEmpty()) {
        return null
    }

    return withTimeoutOrNull(15000L) {

        suspendCancellableCoroutine<Location> {
                continuation ->

            val listener = object : LocationListener {

                override fun onLocationChanged(
                    location: Location
                ) {

                    if (continuation.isActive) {

                        locationManager.removeUpdates(this)

                        continuation.resume(location)
                    }
                }
            }

            continuation.invokeOnCancellation {

                locationManager.removeUpdates(listener)
            }

            try {

                providers.forEach { provider ->

                    locationManager.requestLocationUpdates(
                        provider,
                        0L,
                        0f,
                        listener,
                        Looper.getMainLooper()
                    )
                }

            } catch (e: Exception) {

                locationManager.removeUpdates(listener)

                if (continuation.isActive) {

                    continuation.cancel(
                        CancellationException(
                            "Ошибка получения местоположения",
                            e
                        )
                    )
                }
            }
        }
    }
}

/**
 * Экран карты АЗС и СТО AutoLog.
 *
 * Реализованы:
 * - карта 2ГИС;
 * - GPS;
 * - поиск организаций;
 * - адреса и расстояния;
 * - отображение маркеров;
 * - переход к выбранной организации.
 */
@Composable
fun MapScreen(
    onBack: () -> Unit
) {

    // ========================================
    // Инициализация
    // ========================================

    val context = LocalContext.current

    val sdkContext = remember {

        (context.applicationContext as AutoLogApplication)
            .sdkContext
    }

    val mapViewModel = remember(sdkContext) {

        DefaultMapControllerViewModel(
            sdkContext,
            MapControllerOptions()
        )
    }

    val searchRepository = remember(sdkContext) {

        MapSearchRepository(
            sdkContext = sdkContext,
            androidContext = context.applicationContext
        )
    }

    val scope = rememberCoroutineScope()

    // ========================================
    // Менеджер маркеров
    // ========================================

    var mapObjectManager by remember {

        mutableStateOf<MapObjectManager?>(null)
    }

    // ========================================
    // GPS
    // ========================================

    var permissionGranted by remember {

        mutableStateOf(
            hasLocationPermission(context)
        )
    }

    var requestToken by remember {

        mutableIntStateOf(0)
    }

    var isLocating by remember {

        mutableStateOf(false)
    }

    var locationMessage by remember {

        mutableStateOf(
            "Определение местоположения..."
        )
    }

    var currentLocation by remember {

        mutableStateOf<Location?>(null)
    }

    // ========================================
    // Поиск организаций
    // ========================================

    var isSearching by remember {

        mutableStateOf(false)
    }

    var searchResults by remember {

        mutableStateOf<List<MapPlace>>(
            emptyList()
        )
    }

    var searchMessage by remember {

        mutableStateOf("")
    }

    var selectedSearchType by remember {

        mutableStateOf("")
    }

    var selectedPlace by remember {

        mutableStateOf<MapPlace?>(null)
    }

    // Используем для игнорирования
    // ответов старых запросов.
    var searchToken by remember {

        mutableIntStateOf(0)
    }

    // ========================================
    // Освобождение ресурсов
    // ========================================


    DisposableEffect(mapViewModel, searchRepository) {

        onDispose {

            // Отменяем незавершённое
            // определение города и поиск.
            searchRepository.close()

            try {

                mapObjectManager?.removeAll()

            } catch (e: Exception) {

                Log.e(
                    "AutoLogMaps",
                    "Ошибка удаления маркеров",
                    e
                )
            }

            mapViewModel.close()
        }
    }


    // ========================================
    // Запрос разрешений
    // ========================================

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->

            permissionGranted =
                result[
                    Manifest.permission.ACCESS_FINE_LOCATION
                ] == true ||
                        result[
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ] == true

            if (permissionGranted) {

                locationMessage =
                    "Разрешение получено. " +
                            "Определяем координаты..."

                requestToken++

            } else {

                locationMessage =
                    "Доступ к местоположению запрещён."
            }
        }

    LaunchedEffect(Unit) {

        if (!hasLocationPermission(context)) {

            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // ========================================
    // Создание менеджера объектов
    // ========================================

    LaunchedEffect(mapViewModel) {

        try {

            val map = mapViewModel.awaitMap()

            mapObjectManager =
                MapObjectManager(map)

            Log.d(
                "AutoLogMaps",
                "Менеджер маркеров создан"
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            Log.e(
                "AutoLogMaps",
                "Ошибка создания менеджера маркеров",
                e
            )
        }
    }

    // ========================================
    // GPS и перемещение камеры
    // ========================================

    LaunchedEffect(
        permissionGranted,
        requestToken,
        mapViewModel
    ) {

        if (!permissionGranted) {

            return@LaunchedEffect
        }

        isLocating = true

        locationMessage =
            "Получаем координаты устройства..."

        try {

            val location =
                getDeviceLocation(context)

            if (location == null) {

                locationMessage =
                    "Не удалось определить местоположение."

                return@LaunchedEffect
            }

            // Обновляем GPS.
            currentLocation = location

            locationMessage =
                "Местоположение определено"

            // Устаревший поиск игнорируем.
            searchToken++

            searchResults = emptyList()

            searchMessage = ""

            isSearching = false

            selectedSearchType = ""

            selectedPlace = null

            // Удаляем предыдущие маркеры.
            mapObjectManager?.removeAll()

            // Перемещаем камеру на пользователя.
            val map = mapViewModel.awaitMap()

            map.camera.move(
                CameraPosition(
                    point = GeoPoint(
                        latitude = location.latitude,
                        longitude = location.longitude
                    ),
                    zoom = Zoom(16.0f)
                )
            )

            Log.d(
                "AutoLogMaps",
                "GPS: ${location.latitude}, " +
                        "${location.longitude}"
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: SecurityException) {

            locationMessage =
                "Нет разрешения на геолокацию."

        } catch (e: Exception) {

            locationMessage =
                "Ошибка GPS: " +
                        (e.message ?: "Неизвестная ошибка")

        } finally {

            isLocating = false
        }
    }

    // ========================================
    // Обновление маркеров
    // ========================================

    LaunchedEffect(
        searchResults,
        mapObjectManager
    ) {

        val manager = mapObjectManager
            ?: return@LaunchedEffect

        try {

            // Удаляем предыдущие маркеры.
            manager.removeAll()

            if (searchResults.isEmpty()) {

                return@LaunchedEffect
            }

            // Создаём временную стандартную
            // иконку маркера.
            val markerIcon = imageFromResource(
                sdkContext,
                android.R.drawable.ic_menu_mylocation
            )

            // Маркеры уже созданы
            // в MapSearchRepository.
            val markers = searchResults.mapNotNull {
                    place ->

                place.marker
            }

            // Назначаем им иконки.
            markers.forEach { marker ->

                marker.icon = markerIcon
            }

            // Добавляем все объекты на карту.
            manager.addObjects(markers)

            Log.d(
                "AutoLogMaps",
                "Маркеров добавлено: ${markers.size}"
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            Log.e(
                "AutoLogMaps",
                "Ошибка отображения маркеров",
                e
            )
        }
    }

    // ========================================
    // Поиск АЗС или СТО
    // ========================================

    fun searchPlaces(searchText: String) {

        val location = currentLocation

        if (location == null) {

            searchMessage =
                "Сначала определите местоположение."

            return
        }

        if (isSearching) {
            return
        }

        searchToken++

        val currentSearchToken =
            searchToken

        isSearching = true

        selectedSearchType = searchText

        selectedPlace = null

        searchResults = emptyList()

        searchMessage =
            "Выполняется поиск: $searchText..."

        searchRepository.searchNearby(
            latitude = location.latitude,
            longitude = location.longitude,
            searchText = searchText,

            onResult = { places ->

                scope.launch(Dispatchers.Main) {

                    // Игнорируем устаревшие ответы.
                    if (
                        currentSearchToken != searchToken
                    ) {
                        return@launch
                    }

                    searchResults = places

                    isSearching = false

                    searchMessage =
                        if (places.isEmpty()) {

                            "Организации с координатами " +
                                    "не найдены."

                        } else {

                            "Найдено организаций: " +
                                    "${places.size}"
                        }
                }
            },

            onError = { error ->

                scope.launch(Dispatchers.Main) {

                    if (
                        currentSearchToken != searchToken
                    ) {
                        return@launch
                    }

                    isSearching = false

                    searchResults = emptyList()

                    searchMessage =
                        "Ошибка поиска: $error"
                }
            }
        )
    }

    // ========================================
    // Переход к выбранной организации
    // ========================================

    fun focusOnPlace(place: MapPlace) {

        selectedPlace = place

        scope.launch {

            try {

                val map = mapViewModel.awaitMap()

                map.camera.move(
                    CameraPosition(
                        point = GeoPoint(
                            latitude = place.latitude,
                            longitude = place.longitude
                        ),
                        zoom = Zoom(17.0f)
                    )
                )

                Log.d(
                    "AutoLogMaps",
                    "Выбрана организация: " +
                            place.name
                )

            } catch (e: Exception) {

                Log.e(
                    "AutoLogMaps",
                    "Ошибка перехода к организации",
                    e
                )
            }
        }
    }

    // ========================================
    // Интерфейс экрана
    // ========================================

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {

        // ------------------------------------
        // Назад
        // ------------------------------------

        TextButton(
            onClick = onBack,
            modifier = Modifier.padding(
                start = 8.dp,
                top = 4.dp
            )
        ) {

            Text("← Назад")
        }

        // ------------------------------------
        // Заголовок
        // ------------------------------------

        Text(
            text = "Карта АЗС и СТО",
            style =
                MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                bottom = 8.dp
            )
        )

        // ------------------------------------
        // Статус GPS
        // ------------------------------------

        Text(
            text = locationMessage,
            style =
                MaterialTheme.typography.bodySmall,
            color =
                MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = 16.dp
            )
        )

        // ------------------------------------
        // Координаты
        // ------------------------------------

        currentLocation?.let { location ->

            Text(
                text = String.format(
                    Locale.US,
                    "Широта: %.6f | Долгота: %.6f",
                    location.latitude,
                    location.longitude
                ),
                style =
                    MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp
                )
            )
        }

        // ------------------------------------
        // Кнопка GPS
        // ------------------------------------

        Button(
            onClick = {

                if (hasLocationPermission(context)) {

                    permissionGranted = true

                    requestToken++

                } else {

                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            enabled = !isLocating,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = 10.dp
                )
        ) {

            if (isLocating) {

                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color =
                        MaterialTheme.colorScheme.onPrimary
                )

                Spacer(
                    modifier = Modifier.width(10.dp)
                )

                Text("Определяем местоположение...")

            } else {

                Text("📍 Моё местоположение")
            }
        }

        // ====================================
        // Кнопки поиска
        // ====================================

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {

            Button(
                onClick = {
                    searchPlaces("АЗС")
                },
                enabled = !isSearching &&
                        !isLocating &&
                        currentLocation != null,
                modifier = Modifier.weight(1f)
            ) {

                Text("⛽ Найти АЗС")
            }

            OutlinedButton(
                onClick = {
                    searchPlaces("Автосервис")
                },
                enabled = !isSearching &&
                        !isLocating &&
                        currentLocation != null,
                modifier = Modifier.weight(1f)
            ) {

                Text("🔧 Найти СТО")
            }
        }

        // ------------------------------------
        // Загрузка
        // ------------------------------------

        if (isSearching) {

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        // ------------------------------------
        // Сообщение о результатах
        // ------------------------------------

        if (searchMessage.isNotEmpty()) {

            Text(
                text = searchMessage,
                style =
                    MaterialTheme.typography.bodySmall,
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = 16.dp,
                    vertical = 8.dp
                )
            )
        }

        // ====================================
        // Список организаций
        // ====================================

        if (searchResults.isNotEmpty()) {

            Text(
                text =
                    if (selectedSearchType == "АЗС") {
                        "Найденные АЗС"
                    } else {
                        "Найденные автосервисы"
                    },
                style =
                    MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = 4.dp
                )
            )

            Text(
                text = "Нажмите на организацию, " +
                        "чтобы показать её на карте.",
                style =
                    MaterialTheme.typography.bodySmall,
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = 16.dp
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(
                        rememberScrollState()
                    )
                    .padding(horizontal = 16.dp)
            ) {

                searchResults.forEachIndexed {
                        index, place ->

                    val isSelected =
                        selectedPlace == place

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                focusOnPlace(place)
                            }
                            .padding(vertical = 8.dp)
                    ) {

                        Text(
                            text =
                                "${index + 1}. ${place.name}",
                            style =
                                MaterialTheme.typography.titleSmall,
                            color =
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                        )

                        Spacer(
                            modifier = Modifier.height(4.dp)
                        )

                        Text(
                            text = "Адрес: ${place.address}",
                            style =
                                MaterialTheme.typography.bodySmall,
                            color =
                                MaterialTheme.colorScheme
                                    .onSurfaceVariant
                        )

                        Spacer(
                            modifier = Modifier.height(2.dp)
                        )

                        Text(
                            text =
                                "Расстояние: ${place.distanceText}",
                            style =
                                MaterialTheme.typography.bodySmall,
                            color =
                                MaterialTheme.colorScheme.primary
                        )

                        if (isSelected) {

                            Spacer(
                                modifier = Modifier.height(4.dp)
                            )

                            Text(
                                text = "📍 Показано на карте",
                                style =
                                    MaterialTheme.typography.bodySmall,
                                color =
                                    MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider()
                }
            }
        }

        // ====================================
        // Интерактивная карта 2ГИС
        // ====================================

        AndroidView(
            factory = { androidContext ->

                MapView(androidContext).apply {

                    setMapControllerViewModel(
                        mapViewModel
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}
