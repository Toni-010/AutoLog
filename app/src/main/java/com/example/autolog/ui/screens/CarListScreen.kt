
package com.example.autolog.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import androidx.core.content.ContextCompat

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.repository.ReminderRepository
import com.example.autolog.notifications.ReminderScheduler
import com.example.autolog.ui.viewmodel.CarViewModel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CarListScreen(
    viewModel: CarViewModel
) {

    // ========================================
    // Данные
    // ========================================

    val cars by viewModel.cars.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val database = remember(context) {
        AutoLogDatabase.getDatabase(
            context.applicationContext
        )
    }

    val allRemindersFlow = remember(database) {
        database.reminderDao().getAllReminders()
    }

    val allReminders by allRemindersFlow
        .collectAsStateWithLifecycle(
            initialValue = emptyList()
        )

    val dueRemindersCount = allReminders.count {
        it.status == ReminderRepository.STATUS_DUE
    }

    // ========================================
    // Разрешения на уведомления
    // ========================================

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                ReminderScheduler.checkNow(context)
            }
        }

    LaunchedEffect(context) {

        ReminderScheduler.schedulePeriodic(context)

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU
        ) {

            val permissionGranted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED

            if (!permissionGranted) {

                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }
    }

    // ========================================
    // Проверка напоминаний при возврате
    // ========================================

    DisposableEffect(lifecycleOwner, context) {

        val observer = LifecycleEventObserver {
                _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {
                ReminderScheduler.checkNow(context)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // ========================================
    // Проверка напоминаний при смене пробега
    // ========================================

    val mileageSnapshot = cars.map {
        it.id to it.mileage
    }

    LaunchedEffect(mileageSnapshot) {

        if (cars.isNotEmpty()) {
            ReminderScheduler.checkNow(context)
        }
    }

    // ========================================
    // Состояния навигации
    // ========================================

    var selectedCarId by remember {
        mutableStateOf<Long?>(null)
    }

    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    var showRefuelings by remember {
        mutableStateOf(false)
    }

    var showMaintenance by remember {
        mutableStateOf(false)
    }

    var showReminders by remember {
        mutableStateOf(false)
    }

    var showAllReminders by remember {
        mutableStateOf(false)
    }

    var showStatistics by remember {
        mutableStateOf(false)
    }

    var showExport by remember {
        mutableStateOf(false)
    }

    var showMap by remember {
        mutableStateOf(false)
    }

    // Экран встроенного руководства пользователя.
    var showHelp by remember {
        mutableStateOf(false)
    }

    // ========================================
    // Состояния форм
    // ========================================

    var showAddForm by remember {
        mutableStateOf(false)
    }

    var editingCar by remember {
        mutableStateOf<Car?>(null)
    }

    var deletingCar by remember {
        mutableStateOf<Car?>(null)
    }

    var isDeleting by remember {
        mutableStateOf(false)
    }

    var deleteError by remember {
        mutableStateOf("")
    }

    // ========================================
    // Закрытие карточки автомобиля
    // ========================================

    fun closeCarDetails() {

        selectedCarId = null

        showRefuelings = false
        showMaintenance = false
        showReminders = false
        showAllReminders = false
        showStatistics = false
        showExport = false
        showMap = false
        showHelp = false
    }

    // ========================================
    // Системная кнопка "Назад"
    // ========================================

    BackHandler(
        enabled =
            selectedCar != null &&
                    !showRefuelings &&
                    !showMaintenance &&
                    !showReminders &&
                    !showAllReminders &&
                    !showStatistics &&
                    !showExport &&
                    !showMap &&
                    !showHelp &&
                    !showAddForm &&
                    editingCar == null &&
                    deletingCar == null
    ) {
        closeCarDetails()
    }

    // Возврат с экспорта.
    BackHandler(enabled = showExport) {
        showExport = false
    }

    // Возврат с карты.
    BackHandler(enabled = showMap) {
        showMap = false
    }

    // Возврат со справки.
    BackHandler(enabled = showHelp) {
        showHelp = false
    }

    // ========================================
    // Отображение экранов
    // ========================================

    when {

        // ------------------------------------
        // Встроенная справка AutoLog
        // ------------------------------------

        showHelp -> {

            HelpScreen(
                onBack = {
                    showHelp = false
                }
            )
        }

        // ------------------------------------
        // Карты АЗС и СТО
        // ------------------------------------

        showMap -> {

            MapScreen(
                onBack = {
                    showMap = false
                }
            )
        }

        // ------------------------------------
        // Экспорт данных
        // ------------------------------------

        showExport -> {

            ExportRoute(
                cars = cars,
                database = database,
                onBack = {
                    showExport = false
                }
            )
        }

        // ------------------------------------
        // Статистика
        // ------------------------------------

        showStatistics -> {

            StatisticsRoute(
                cars = cars,
                onBack = {
                    showStatistics = false
                }
            )
        }

        // ------------------------------------
        // Все напоминания
        // ------------------------------------

        showAllReminders -> {

            AllRemindersRoute(
                cars = cars,

                onBack = {
                    showAllReminders = false
                },

                onOpenCar = { carId ->

                    selectedCarId = carId

                    showReminders = true
                    showRefuelings = false
                    showMaintenance = false
                    showAllReminders = false
                    showStatistics = false
                    showExport = false
                    showMap = false
                    showHelp = false
                }
            )
        }

        // ------------------------------------
        // Напоминания автомобиля
        // ------------------------------------

        selectedCar != null && showReminders -> {

            ReminderListRoute(
                car = selectedCar,

                onBack = {
                    showReminders = false
                }
            )
        }

        // ------------------------------------
        // История ТО и ремонтов
        // ------------------------------------

        selectedCar != null && showMaintenance -> {

            MaintenanceHistoryRoute(
                car = selectedCar,

                onBack = {
                    showMaintenance = false
                }
            )
        }

        // ------------------------------------
        // История заправок
        // ------------------------------------

        selectedCar != null && showRefuelings -> {

            RefuelingHistoryRoute(
                car = selectedCar,

                onBack = {
                    showRefuelings = false
                }
            )
        }

        // ------------------------------------
        // Карточка автомобиля
        // ------------------------------------

        selectedCar != null -> {

            CarDetailScreen(
                car = selectedCar,

                onBack = {
                    closeCarDetails()
                },

                onEdit = {
                    editingCar = selectedCar
                },

                onDelete = {
                    deleteError = ""
                    deletingCar = selectedCar
                },

                onRefuelings = {

                    showRefuelings = true
                    showMaintenance = false
                    showReminders = false
                    showAllReminders = false
                },

                onMaintenance = {

                    showRefuelings = false
                    showMaintenance = true
                    showReminders = false
                    showAllReminders = false
                },

                onReminders = {

                    showRefuelings = false
                    showMaintenance = false
                    showReminders = true
                    showAllReminders = false
                }
            )
        }

        // ------------------------------------
        // Главный экран AutoLog
        // ------------------------------------

        else -> {

            Scaffold(
                containerColor =
                    MaterialTheme.colorScheme.background,

                topBar = {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(16.dp),

                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Text(
                            text = "Мои автомобили",
                            style = MaterialTheme.typography
                                .headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = "Выберите автомобиль или добавьте новый",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )

                        Text(
                            text = "Автомобилей: ${cars.size} / 10",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )

                        // ----------------------------
                        // Все напоминания
                        // ----------------------------

                        OutlinedButton(
                            onClick = {
                                showAllReminders = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor =
                                        MaterialTheme.colorScheme.primary
                                )
                        ) {

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Text(
                                    text = "🔔 Все напоминания",
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(
                                    modifier = Modifier.weight(1f)
                                )

                                if (dueRemindersCount > 0) {

                                    Badge(
                                        containerColor =
                                            MaterialTheme.colorScheme.error,
                                        contentColor =
                                            MaterialTheme.colorScheme.onError
                                    ) {

                                        Text(
                                            dueRemindersCount.toString()
                                        )
                                    }
                                }
                            }
                        }

                        // ----------------------------
                        // Статистика
                        // ----------------------------

                        OutlinedButton(
                            onClick = {
                                showStatistics = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor =
                                        MaterialTheme.colorScheme.primary
                                )
                        ) {

                            Text("📊 Статистика")
                        }

                        // ----------------------------
                        // Экспорт CSV и PDF
                        // ----------------------------

                        OutlinedButton(
                            onClick = {
                                showExport = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor =
                                        MaterialTheme.colorScheme.primary
                                )
                        ) {

                            Text("📁 Экспорт данных")
                        }

                        // ----------------------------
                        // Карты 2ГИС
                        // ----------------------------

                        OutlinedButton(
                            onClick = {
                                showMap = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor =
                                        MaterialTheme.colorScheme.primary
                                )
                        ) {

                            Text("🗺 Карты АЗС и СТО")
                        }

                        // ----------------------------
                        // Встроенная справка
                        // ----------------------------

                        OutlinedButton(
                            onClick = {
                                showHelp = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor =
                                        MaterialTheme.colorScheme.primary
                                )
                        ) {

                            Text("📖 Справка")
                        }

                        // ----------------------------
                        // Просроченные напоминания
                        // ----------------------------

                        if (dueRemindersCount > 0) {

                            Text(
                                text = "Требуют выполнения: " +
                                        dueRemindersCount,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },

                // ----------------------------
                // Добавление автомобиля
                // ----------------------------

                floatingActionButton = {

                    FloatingActionButton(
                        onClick = {
                            showAddForm = true
                        },
                        containerColor =
                            MaterialTheme.colorScheme.primary
                    ) {

                        Text(
                            text = "+",
                            style = MaterialTheme.typography
                                .headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

            ) { paddingValues ->

                if (cars.isEmpty()) {

                    // ----------------------------
                    // Пустой список автомобилей
                    // ----------------------------

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(24.dp),

                        contentAlignment = Alignment.Center
                    ) {

                        Card(
                            modifier = Modifier.fillMaxWidth(),

                            colors = CardDefaults.cardColors(
                                containerColor =
                                    MaterialTheme.colorScheme.surface
                            )
                        ) {

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),

                                horizontalAlignment =
                                    Alignment.CenterHorizontally,

                                verticalArrangement =
                                    Arrangement.spacedBy(12.dp)
                            ) {

                                Text(
                                    text = "🚗",
                                    style = MaterialTheme.typography
                                        .displayMedium
                                )

                                Text(
                                    text = "Автомобилей пока нет",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Text(
                                    text = "Нажмите +, чтобы добавить " +
                                            "первый автомобиль.",
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )

                                Button(
                                    onClick = {
                                        showAddForm = true
                                    }
                                ) {

                                    Text("Добавить автомобиль")
                                }
                            }
                        }
                    }

                } else {

                    // ----------------------------
                    // Список автомобилей
                    // ----------------------------

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(horizontal = 16.dp),

                        verticalArrangement =
                            Arrangement.spacedBy(12.dp),

                        contentPadding = PaddingValues(
                            bottom = 96.dp
                        )
                    ) {

                        items(
                            items = cars,
                            key = { car -> car.id }
                        ) { car ->

                            AutoLogCarItem(
                                car = car,

                                onOpen = {

                                    selectedCarId = car.id

                                    showRefuelings = false
                                    showMaintenance = false
                                    showReminders = false
                                    showAllReminders = false
                                    showStatistics = false
                                    showExport = false
                                    showMap = false
                                    showHelp = false
                                },

                                onEdit = {
                                    editingCar = car
                                },

                                onDelete = {
                                    deleteError = ""
                                    deletingCar = car
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // ========================================
    // Добавление автомобиля
    // ========================================

    if (showAddForm) {

        CarFormScreen(
            existingCars = cars,

            onSave = { car ->

                viewModel.saveCar(car)

                Toast.makeText(
                    context,
                    "Автомобиль успешно добавлен",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                showAddForm = false
            }
        )
    }

    // ========================================
    // Редактирование автомобиля
    // ========================================

    editingCar?.let { car ->

        CarFormScreen(
            existingCars = cars,
            initialCar = car,

            onSave = { updatedCar ->

                viewModel.saveCar(updatedCar)

                Toast.makeText(
                    context,
                    "Автомобиль успешно обновлён",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                editingCar = null
            }
        )
    }

    // ========================================
    // Удаление автомобиля
    // ========================================

    deletingCar?.let { car ->

        AlertDialog(
            onDismissRequest = {

                if (!isDeleting) {
                    deletingCar = null
                    deleteError = ""
                }
            },

            title = {
                Text("Удаление автомобиля")
            },

            text = {

                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = "Вы действительно хотите удалить " +
                                "${car.brand} ${car.model} " +
                                "(${car.licensePlate})?"
                    )

                    Text(
                        text = "Все связанные с автомобилем " +
                                "заправки, записи обслуживания " +
                                "и напоминания также будут удалены.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text(
                        text = "Это действие нельзя отменить.",
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (deleteError.isNotEmpty()) {

                        Text(
                            text = deleteError,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },

            confirmButton = {

                Button(
                    enabled = !isDeleting,

                    colors = ButtonDefaults.buttonColors(
                        containerColor =
                            MaterialTheme.colorScheme.error,
                        contentColor =
                            MaterialTheme.colorScheme.onError
                    ),

                    onClick = {

                        if (!isDeleting) {

                            isDeleting = true
                            deleteError = ""

                            scope.launch {

                                try {

                                    viewModel.deleteCarAwait(car)

                                    if (selectedCarId == car.id) {
                                        closeCarDetails()
                                    }

                                    deletingCar = null

                                    Toast.makeText(
                                        context,
                                        "Автомобиль успешно удалён",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (
                                    e: CancellationException
                                ) {

                                    throw e

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка удаления автомобиля",
                                        e
                                    )

                                    deleteError =
                                        "Не удалось удалить автомобиль. " +
                                                "Попробуйте ещё раз."

                                } finally {

                                    isDeleting = false
                                }
                            }
                        }
                    }
                ) {

                    if (isDeleting) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onError
                        )

                    } else {

                        Text("Удалить")
                    }
                }
            },

            dismissButton = {

                TextButton(
                    enabled = !isDeleting,

                    onClick = {
                        deletingCar = null
                        deleteError = ""
                    }
                ) {

                    Text("Отмена")
                }
            },

            containerColor =
                MaterialTheme.colorScheme.surface
        )
    }
}

// ========================================
// Карточка автомобиля
// ========================================

@Composable
private fun AutoLogCarItem(
    car: Car,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            Text(
                text = "🚗 ${car.brand} ${car.model}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = car.licensePlate,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider()

            AutoLogCarInfoRow(
                label = "Год выпуска",
                value = car.year.toString()
            )

            AutoLogCarInfoRow(
                label = "Пробег",
                value = "${car.mileage} км"
            )

            AutoLogCarInfoRow(
                label = "Топливо",
                value = car.fuelType
            )

            HorizontalDivider()

            Button(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth()
            ) {

                Text("Открыть автомобиль")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {

                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                ) {

                    Text("Изменить")
                }

                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = "Удалить",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

// ========================================
// Строка характеристик автомобиля
// ========================================

@Composable
private fun AutoLogCarInfoRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier.fillMaxWidth(),

        horizontalArrangement =
            Arrangement.SpaceBetween,

        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
