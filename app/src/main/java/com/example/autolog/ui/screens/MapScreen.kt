
package com.example.autolog.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.util.Log
import android.widget.Toast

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

private const val MAP_TAG = "AutoLogMaps"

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
 * Получение координат через GPS
 * или сетевого провайдера Android.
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
 * Открывает маршрут во внешнем 2ГИС.
 *
 * Сначала пробует мобильное приложение,
 * затем — веб-версию.
 *
 * Используется проверенный формат:
 * /directions/points/from|to
 */
private fun openRouteIn2Gis(
    context: Context,
    location: Location,
    place: MapPlace
) {

    // Для ссылок 2ГИС:
    // сначала долгота, затем широта.
    val from =
        "${location.longitude},${location.latitude}"

    val to =
        "${place.longitude},${place.latitude}"

    // Мобильная ссылка.
    val appUri = Uri.parse(
        "dgis://2gis.ru/routeSearch/" +
                "rsType/car/from/$from/to/$to"
    )

    // Проверенный формат веб-маршрута.
    val webUri = Uri.parse(
        "https://2gis.ru/directions/points/" +
                "$from%7C$to"
    )

    Log.d(
        MAP_TAG,
        "Маршрут к организации: ${place.name}"
    )

    Log.d(
        MAP_TAG,
        "Начальная точка: $from"
    )

    Log.d(
        MAP_TAG,
        "Конечная точка: $to"
    )

    try {

        val appIntent = Intent(
            Intent.ACTION_VIEW,
            appUri
        ).apply {

            setPackage("ru.dublgis.dgismobile")
        }

        context.startActivity(appIntent)

        Log.d(
            MAP_TAG,
            "Маршрут открыт в мобильном 2ГИС"
        )

    } catch (e: ActivityNotFoundException) {

        try {

            val webIntent = Intent(
                Intent.ACTION_VIEW,
                webUri
            )

            context.startActivity(webIntent)

            Log.d(
                MAP_TAG,
                "Маршрут открыт в браузере"
            )

        } catch (webError: Exception) {

            Log.e(
                MAP_TAG,
                "Ошибка открытия веб-маршрута",
                webError
            )

            Toast.makeText(
                context,
                "Не удалось открыть маршрут",
                Toast.LENGTH_LONG
            ).show()
        }

    } catch (e: Exception) {

        Log.e(
            MAP_TAG,
            "Ошибка открытия маршрута",
            e
        )

        Toast.makeText(
            context,
            "Не удалось открыть 2ГИС",
            Toast.LENGTH_LONG
        ).show()
    }
}

/**
 * Экран карт AutoLog.
 *
 * Реализованы:
 * - карта 2ГИС;
 * - GPS;
 * - поиск АЗС и СТО;
 * - список найденных организаций;
 * - сворачивание списка;
 * - выбор организации;
 * - перемещение камеры;
 * - построение маршрута.
 *
 * Дополнительные маркеры не используются.
 */
@Composable
fun MapScreen(
    onBack: () -> Unit
) {

    // ========================================
    // Контексты и SDK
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
    // Состояния геолокации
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
    // Состояния поиска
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

    // Новый параметр:
    // развёрнут ли список организаций.
    var isListExpanded by remember {

        mutableStateOf(false)
    }

    // Защита от устаревших ответов.
    var searchToken by remember {

        mutableIntStateOf(0)
    }

    // ========================================
    // Освобождение ресурсов
    // ========================================

    DisposableEffect(
        mapViewModel,
        searchRepository
    ) {

        onDispose {

            // Отменяем незавершённые операции.
            searchRepository.close()

            // Закрываем контроллер карты.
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

    // ========================================
    // Проверка разрешений при запуске
    // ========================================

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
    // Получение GPS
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
                    "Не удалось определить местоположение. " +
                            "Проверьте GPS."

                return@LaunchedEffect
            }

            currentLocation = location

            locationMessage =
                "Местоположение определено"

            // При новом GPS сбрасываем
            // результаты предыдущего поиска.
            searchToken++

            searchResults = emptyList()

            searchMessage = ""

            isSearching = false

            selectedSearchType = ""

            selectedPlace = null

            isListExpanded = false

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
                MAP_TAG,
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
    // Поиск организаций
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

        val currentSearchToken = searchToken

        isSearching = true

        selectedSearchType = searchText

        selectedPlace = null

        searchResults = emptyList()

        isListExpanded = false

        searchMessage =
            "Выполняется поиск: $searchText..."

        searchRepository.searchNearby(
            latitude = location.latitude,
            longitude = location.longitude,
            searchText = searchText,

            onResult = { places ->

                scope.launch(Dispatchers.Main) {

                    if (
                        currentSearchToken != searchToken
                    ) {
                        return@launch
                    }

                    searchResults = places

                    isSearching = false

                    // После успешного поиска
                    // раскрываем список.
                    isListExpanded = places.isNotEmpty()

                    searchMessage =
                        if (places.isEmpty()) {

                            "Поблизости организации " +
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

                    isListExpanded = false

                    searchMessage =
                        "Ошибка поиска: $error"
                }
            }
        )
    }

    // ========================================
    // Выбор организации
    // ========================================

    fun focusOnPlace(place: MapPlace) {

        selectedPlace = place

        // После выбора сворачиваем список.
        // Карта получает больше места.
        isListExpanded = false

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
                    MAP_TAG,
                    "Выбрана организация: " +
                            place.name
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Log.e(
                    MAP_TAG,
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
        // Кнопка назад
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
        // Моё местоположение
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
                    vertical = 8.dp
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
        // Индикатор загрузки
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
        // Сообщение поиска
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
                    vertical = 6.dp
                )
            )
        }

        // ====================================
        // Сворачиваемый список
        // ====================================

        if (searchResults.isNotEmpty()) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 8.dp,
                        top = 2.dp
                    ),

                horizontalArrangement =
                    Arrangement.SpaceBetween
            ) {

                Text(
                    text =
                        if (selectedSearchType == "АЗС") {
                            "Найденные АЗС"
                        } else {
                            "Найденные СТО"
                        },

                    style =
                        MaterialTheme.typography.titleSmall,

                    modifier = Modifier.padding(top = 12.dp)
                )

                TextButton(
                    onClick = {

                        isListExpanded = !isListExpanded
                    }
                ) {

                    Text(
                        if (isListExpanded) {
                            "▲ Свернуть"
                        } else {
                            "▼ Показать список"
                        }
                    )
                }
            }

            // --------------------------------
            // Развёрнутое содержимое
            // --------------------------------

            if (isListExpanded) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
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
                                modifier = Modifier.height(3.dp)
                            )

                            Text(
                                text =
                                    "Адрес: ${place.address}",

                                style =
                                    MaterialTheme.typography.bodySmall,

                                color =
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                            )

                            Text(
                                text =
                                    "Расстояние: " +
                                            place.distanceText,

                                style =
                                    MaterialTheme.typography.bodySmall,

                                color =
                                    MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider()
                    }
                }
            }
        }

        // ====================================
        // Выбранная организация
        // ====================================

        selectedPlace?.let { place ->

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 6.dp
                    )
            ) {

                Text(
                    text = "Выбрано: ${place.name}",

                    style =
                        MaterialTheme.typography.titleSmall,

                    color =
                        MaterialTheme.colorScheme.primary
                )

                Spacer(
                    modifier = Modifier.height(3.dp)
                )

                Text(
                    text = place.address,

                    style =
                        MaterialTheme.typography.bodySmall,

                    color =
                        MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text =
                        "По прямой: ${place.distanceText}",

                    style =
                        MaterialTheme.typography.bodySmall
                )
            }

            // --------------------------------
            // Построить маршрут
            // --------------------------------

            Button(
                onClick = {

                    val location = currentLocation

                    if (location != null) {

                        openRouteIn2Gis(
                            context = context,
                            location = location,
                            place = place
                        )

                    } else {

                        Toast.makeText(
                            context,
                            "Сначала определите местоположение",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },

                enabled = currentLocation != null,

                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 4.dp
                    )
            ) {

                Text("🚗 Построить маршрут")
            }
        }

        // ====================================
        // Карта 2ГИС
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
