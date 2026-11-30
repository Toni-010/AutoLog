
package com.example.autolog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.*

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.repository.ExportRepository

import com.example.autolog.export.ExportCsvBuilder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.time.LocalDate

/**
 * Тип данных, которые пользователь
 * хочет сохранить в CSV.
 */
private enum class CsvExportType(
    val title: String,
    val filePart: String
) {
    REFUELINGS(
        title = "История заправок",
        filePart = "refuelings"
    ),

    MAINTENANCE(
        title = "ТО и ремонты",
        filePart = "maintenance"
    ),

    REMINDERS(
        title = "Напоминания",
        filePart = "reminders"
    )
}

/**
 * Точка входа на экран экспорта.
 *
 * Получаем базу из существующего
 * механизма создания AutoLogDatabase.
 */
@Composable
fun ExportRoute(
    cars: List<Car>,
    database: AutoLogDatabase,
    onBack: () -> Unit
) {

    val repository = remember(database) {
        ExportRepository(database)
    }

    ExportScreen(
        cars = cars,
        repository = repository,
        onBack = onBack
    )
}

/**
 * Пользовательский интерфейс экспорта CSV.
 */
@Composable
fun ExportScreen(
    cars: List<Car>,
    repository: ExportRepository,
    onBack: () -> Unit
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // null означает "Все автомобили".
    var selectedCarId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    // Выбранный вид экспорта.
    var selectedType by rememberSaveable {
        mutableStateOf(
            CsvExportType.REFUELINGS
        )
    }

    // Состояние выпадающего списка.
    var carMenuExpanded by remember {
        mutableStateOf(false)
    }

    var isBusy by remember {
        mutableStateOf(false)
    }

    var statusMessage by remember {
        mutableStateOf<String?>(null)
    }

    // Данные, ожидающие сохранения.
    var pendingCsvBytes by remember {
        mutableStateOf<ByteArray?>(null)
    }

    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    val selectedCarTitle = if (
        selectedCarId == null
    ) {
        "Все автомобили"
    } else if (selectedCar != null) {
        "${selectedCar.brand} ${selectedCar.model}"
    } else {
        "Автомобиль не найден"
    }

    /**
     * Окно Android для выбора места
     * сохранения CSV-файла.
     */
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "text/csv"
        )
    ) { uri ->

        val bytes = pendingCsvBytes

        if (uri == null) {
            // Пользователь отменил выбор файла.
            pendingCsvBytes = null
            isBusy = false
            statusMessage = "Сохранение отменено."

        } else if (bytes == null) {
            isBusy = false
            statusMessage =
                "Нет подготовленных данных для сохранения."

        } else {

            scope.launch {
                try {

                    withContext(Dispatchers.IO) {

                        val outputStream =
                            context.contentResolver
                                .openOutputStream(uri, "w")
                                ?: error(
                                    "Не удалось открыть файл"
                                )

                        outputStream.use { stream ->
                            stream.write(bytes)
                            stream.flush()
                        }
                    }

                    statusMessage =
                        "CSV-файл успешно сохранён."

                } catch (e: Exception) {

                    statusMessage =
                        "Ошибка сохранения: " +
                                (e.message ?: "Неизвестная ошибка")

                } finally {

                    pendingCsvBytes = null
                    isBusy = false
                }
            }
        }
    }

    /**
     * Начинает экспорт выбранного раздела.
     */
    fun startExport() {

        if (isBusy) return

        // Защита от случая, когда машина
        // была удалена после выбора.
        if (
            selectedCarId != null &&
            selectedCar == null
        ) {
            statusMessage =
                "Выбранный автомобиль больше не существует."
            return
        }

        isBusy = true
        statusMessage = null

        scope.launch {

            try {

                // Получаем записи из Room
                // и формируем CSV вне главного потока.
                val bytes = withContext(
                    Dispatchers.IO
                ) {

                    val data = repository.loadExportData(
                        carId = selectedCarId
                    )

                    when (selectedType) {

                        CsvExportType.REFUELINGS ->
                            ExportCsvBuilder
                                .buildRefuelings(data)

                        CsvExportType.MAINTENANCE ->
                            ExportCsvBuilder
                                .buildMaintenance(data)

                        CsvExportType.REMINDERS ->
                            ExportCsvBuilder
                                .buildReminders(data)
                    }
                }

                pendingCsvBytes = bytes

                // Формируем имя файла.
                val date = LocalDate.now()

                val carPart =
                    selectedCarId?.let {
                        "car_${it}"
                    } ?: "all_cars"

                val fileName =
                    "autolog_${selectedType.filePart}_" +
                            "${carPart}_${date}.csv"

                // Открываем системный диалог.
                saveCsvLauncher.launch(fileName)

            } catch (e: Exception) {

                pendingCsvBytes = null
                isBusy = false

                statusMessage =
                    "Ошибка экспорта: " +
                            (e.message ?: "Неизвестная ошибка")
            }
        }
    }

    // -----------------------------------
    // Интерфейс экрана
    // -----------------------------------

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),

        verticalArrangement =
            Arrangement.spacedBy(16.dp)
    ) {

        // Кнопка назад.
        TextButton(
            onClick = onBack,
            enabled = !isBusy
        ) {
            Text("← Назад")
        }

        Text(
            text = "Экспорт данных",
            style = MaterialTheme.typography
                .headlineMedium
        )

        Text(
            text = "Выберите автомобиль и данные, " +
                    "которые хотите сохранить.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme
                .onSurfaceVariant
        )

        // -----------------------------------
        // Выбор автомобиля
        // -----------------------------------

        Text(
            text = "Автомобиль",
            style = MaterialTheme.typography.titleMedium
        )

        Box(
            modifier = Modifier.fillMaxWidth()
        ) {

            OutlinedButton(
                onClick = {
                    carMenuExpanded = true
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isBusy
            ) {
                Text(selectedCarTitle)
                Spacer(Modifier.weight(1f))
                Text("▼")
            }

            DropdownMenu(
                expanded = carMenuExpanded,
                onDismissRequest = {
                    carMenuExpanded = false
                }
            ) {

                DropdownMenuItem(
                    text = {
                        Text("Все автомобили")
                    },
                    onClick = {
                        selectedCarId = null
                        carMenuExpanded = false
                    }
                )

                cars.forEach { car ->

                    DropdownMenuItem(
                        text = {
                            Text(
                                "${car.brand} ${car.model}"
                            )
                        },
                        onClick = {
                            selectedCarId = car.id
                            carMenuExpanded = false
                        }
                    )
                }
            }
        }

        HorizontalDivider()

        // -----------------------------------
        // Выбор вида данных
        // -----------------------------------

        Text(
            text = "Что экспортировать?",
            style = MaterialTheme.typography.titleMedium
        )

        CsvExportType.entries.forEach { type ->

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                RadioButton(
                    selected = selectedType == type,
                    onClick = {
                        selectedType = type
                    },
                    enabled = !isBusy
                )

                Text(
                    text = type.title,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        HorizontalDivider()

        // -----------------------------------
        // Кнопка экспорта
        // -----------------------------------

        Button(
            onClick = {
                startExport()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = !isBusy
        ) {

            if (isBusy) {

                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

                Text("Подготовка / сохранение...")

            } else {

                Text("Сохранить CSV")
            }
        }

        Text(
            text = "Файл сохраняется в формате CSV " +
                    "с кодировкой UTF-8. " +
                    "Место сохранения выбирается в Android.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme
                .onSurfaceVariant
        )

        // -----------------------------------
        // Результат операции
        // -----------------------------------

        statusMessage?.let { message ->

            HorizontalDivider()

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
