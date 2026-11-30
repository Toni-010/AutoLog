
package com.example.autolog.ui.screens

import android.net.Uri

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
import com.example.autolog.export.PdfReportBuilder

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.time.LocalDate

/**
 * Тип данных для экспорта в CSV.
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
 * Создаём Repository на основе уже
 * существующей базы AutoLog.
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
 * Экран экспорта CSV и PDF.
 */
@Composable
fun ExportScreen(
    cars: List<Car>,
    repository: ExportRepository,
    onBack: () -> Unit
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // -------------------------------------
    // Выбор автомобиля
    // -------------------------------------

    // null = все автомобили.
    var selectedCarId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    var carMenuExpanded by remember {
        mutableStateOf(false)
    }

    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    val selectedCarTitle = when {

        selectedCarId == null ->
            "Все автомобили"

        selectedCar != null ->
            "${selectedCar.brand} ${selectedCar.model}"

        else ->
            "Автомобиль не найден"
    }

    // -------------------------------------
    // Выбор типа данных CSV
    // -------------------------------------

    var selectedType by rememberSaveable {
        mutableStateOf(
            CsvExportType.REFUELINGS
        )
    }

    // -------------------------------------
    // Состояние экспорта
    // -------------------------------------

    var isBusy by remember {
        mutableStateOf(false)
    }

    var statusMessage by remember {
        mutableStateOf<String?>(null)
    }

    // Здесь временно храним готовые байты
    // CSV или PDF перед сохранением.
    var pendingFileBytes by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var pendingFormat by remember {
        mutableStateOf("")
    }

    /**
     * Записывает подготовленный файл по URI,
     * полученному из системного окна Android.
     */
    fun savePreparedFile(uri: Uri?) {

        if (uri == null) {

            pendingFileBytes = null
            pendingFormat = ""
            isBusy = false

            statusMessage = "Сохранение отменено."
            return
        }

        val bytes = pendingFileBytes
        val format = pendingFormat

        if (bytes == null) {

            isBusy = false
            statusMessage =
                "Нет подготовленного файла для сохранения."
            return
        }

        scope.launch {

            try {

                withContext(Dispatchers.IO) {

                    val stream =
                        context.contentResolver
                            .openOutputStream(uri, "w")
                            ?: error(
                                "Не удалось открыть файл"
                            )

                    stream.use { output ->

                        output.write(bytes)
                        output.flush()
                    }
                }

                statusMessage =
                    "$format-файл успешно сохранён."

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                statusMessage =
                    "Ошибка сохранения $format: " +
                            (e.message ?: "Неизвестная ошибка")

            } finally {

                pendingFileBytes = null
                pendingFormat = ""
                isBusy = false
            }
        }
    }

    // -------------------------------------
    // Системный диалог сохранения CSV
    // -------------------------------------

    val saveCsvLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.CreateDocument(
                    "text/csv"
                )
        ) { uri ->

            savePreparedFile(uri)
        }

    // -------------------------------------
    // НОВОЕ: сохранение PDF
    // -------------------------------------

    val savePdfLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.CreateDocument(
                    "application/pdf"
                )
        ) { uri ->

            savePreparedFile(uri)
        }

    // -------------------------------------
    // Запуск экспорта CSV
    // -------------------------------------

    fun startCsvExport() {

        if (isBusy) return

        if (
            selectedCarId != null &&
            selectedCar == null
        ) {

            statusMessage =
                "Выбранный автомобиль не найден."
            return
        }

        isBusy = true
        statusMessage = null

        // Запоминаем выбор до начала
        // асинхронной операции.
        val carId = selectedCarId
        val csvType = selectedType

        scope.launch {

            try {

                val bytes = withContext(
                    Dispatchers.IO
                ) {

                    val data =
                        repository.loadExportData(
                            carId = carId
                        )

                    when (csvType) {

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

                pendingFileBytes = bytes
                pendingFormat = "CSV"

                val carPart = carId?.let {
                    "car_$it"
                } ?: "all_cars"

                val fileName =
                    "autolog_${csvType.filePart}_" +
                            "${carPart}_${LocalDate.now()}.csv"

                saveCsvLauncher.launch(fileName)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                pendingFileBytes = null
                pendingFormat = ""
                isBusy = false

                statusMessage =
                    "Ошибка экспорта CSV: " +
                            (e.message ?: "Неизвестная ошибка")
            }
        }
    }

    // -------------------------------------
    // НОВОЕ: запуск экспорта PDF
    // -------------------------------------

    fun startPdfExport() {

        if (isBusy) return

        if (
            selectedCarId != null &&
            selectedCar == null
        ) {

            statusMessage =
                "Выбранный автомобиль не найден."
            return
        }

        isBusy = true
        statusMessage = null

        val carId = selectedCarId

        // Копируем список автомобилей
        // для текущего отчёта.
        val carsSnapshot = cars.toList()

        scope.launch {

            try {

                // Получаем реальные записи из Room
                // и создаём PDF вне UI-потока.
                val bytes = withContext(
                    Dispatchers.IO
                ) {

                    val data =
                        repository.loadExportData(
                            carId = carId
                        )

                    PdfReportBuilder.build(
                        data = data,
                        cars = carsSnapshot
                    )
                }

                pendingFileBytes = bytes
                pendingFormat = "PDF"

                val carPart = carId?.let {
                    "car_$it"
                } ?: "all_cars"

                val fileName =
                    "autolog_report_${carPart}_" +
                            "${LocalDate.now()}.pdf"

                // Android предложит выбрать папку
                // и имя PDF-файла.
                savePdfLauncher.launch(fileName)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                pendingFileBytes = null
                pendingFormat = ""
                isBusy = false

                statusMessage =
                    "Ошибка экспорта PDF: " +
                            (e.message ?: "Неизвестная ошибка")
            }
        }
    }

    // -------------------------------------
    // Интерфейс
    // -------------------------------------

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(
                rememberScrollState()
            )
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
            style =
                MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Сохраните данные AutoLog " +
                    "в CSV или сформируйте PDF-отчёт.",
            style = MaterialTheme.typography.bodyMedium,
            color =
                MaterialTheme.colorScheme.onSurfaceVariant
        )

        // ---------------------------------
        // Выбор автомобиля
        // ---------------------------------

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

                enabled = !isBusy,

                modifier = Modifier.fillMaxWidth()
            ) {

                Text(selectedCarTitle)

                Spacer(
                    modifier = Modifier.weight(1f)
                )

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
                                "${car.brand} ${car.model} " +
                                        "(${car.licensePlate})"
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

        // ---------------------------------
        // Раздел экспорта CSV
        // ---------------------------------

        Text(
            text = "Экспорт CSV",
            style = MaterialTheme.typography.titleLarge
        )

        Text(
            text = "Выберите данные для экспорта " +
                    "в Excel или другую программу.",
            style = MaterialTheme.typography.bodySmall,
            color =
                MaterialTheme.colorScheme.onSurfaceVariant
        )

        CsvExportType.entries.forEach { type ->

            Row(
                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically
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
                    style =
                        MaterialTheme.typography.bodyLarge
                )
            }
        }

        OutlinedButton(
            onClick = {
                startCsvExport()
            },

            enabled = !isBusy,

            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {

            Text("📁 Сохранить CSV")
        }

        HorizontalDivider()

        // ---------------------------------
        // НОВОЕ: раздел экспорта PDF
        // ---------------------------------

        Text(
            text = "Полный PDF-отчёт",
            style = MaterialTheme.typography.titleLarge
        )

        Text(
            text = "Отчёт включает информацию " +
                    "об автомобилях, сводные расходы, " +
                    "заправки, ТО и ремонты, " +
                    "а также напоминания.",
            style = MaterialTheme.typography.bodyMedium,
            color =
                MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = {
                startPdfExport()
            },

            enabled = !isBusy,

            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {

            Text("📄 Сохранить PDF")
        }

        // ---------------------------------
        // Индикатор подготовки
        // ---------------------------------

        if (isBusy) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically,

                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp
                )

                Text(
                    "Подготовка или сохранение файла..."
                )
            }
        }

        // ---------------------------------
        // Сообщение о результате
        // ---------------------------------

        statusMessage?.let { message ->

            HorizontalDivider()

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Text(
            text = "Место сохранения выбирается " +
                    "в системном окне Android. " +
                    "Для работы не требуется " +
                    "разрешение на доступ ко всем файлам.",
            style = MaterialTheme.typography.bodySmall,
            color =
                MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
