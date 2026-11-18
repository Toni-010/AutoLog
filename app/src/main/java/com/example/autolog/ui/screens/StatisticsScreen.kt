
package com.example.autolog.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions

import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.repository.StatisticsRepository

import com.example.autolog.domain.statistics.MonthlyExpenses
import com.example.autolog.domain.statistics.StatisticsPeriod

import com.example.autolog.ui.viewmodel.StatisticsViewModel
import com.example.autolog.ui.viewmodel.StatisticsViewModelFactory

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

// -------------------------------------------------
// Маршрут экрана: создаёт Repository и ViewModel
// -------------------------------------------------

@Composable
fun StatisticsRoute(
    cars: List<Car>,
    onBack: () -> Unit
) {

    val context = LocalContext.current

    val database = remember(context) {
        AutoLogDatabase.getDatabase(
            context.applicationContext
        )
    }

    val repository = remember(database) {
        StatisticsRepository(
            refuelingDao = database.refuelingDao(),
            maintenanceDao = database.maintenanceDao()
        )
    }

    val factory = remember(repository) {
        StatisticsViewModelFactory(repository)
    }

    val statisticsViewModel: StatisticsViewModel = viewModel(
        key = "autolog_statistics",
        factory = factory
    )

    StatisticsScreen(
        cars = cars,
        viewModel = statisticsViewModel,
        onBack = onBack
    )
}

// -------------------------------------------------
// Основной экран статистики
// -------------------------------------------------

@Composable
fun StatisticsScreen(
    cars: List<Car>,
    viewModel: StatisticsViewModel,
    onBack: () -> Unit
) {

    val statistics by viewModel.statistics
        .collectAsStateWithLifecycle()

    val selectedCarId by viewModel.selectedCarId
        .collectAsStateWithLifecycle()

    val selectedPeriod by viewModel.selectedPeriod
        .collectAsStateWithLifecycle()

    // Выпадающий список автомобилей.
    var carMenuExpanded by remember {
        mutableStateOf(false)
    }

    // Диалог выбора произвольного периода.
    var showCustomPeriodDialog by remember {
        mutableStateOf(false)
    }

    // Выбранный вариант периода.
    // 0 - месяц, 1 - квартал,
    // 2 - год, 3 - произвольный.
    var periodOption by remember {
        mutableIntStateOf(0)
    }

    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    val carTitle = if (selectedCarId == null) {
        "Все автомобили"
    } else {
        selectedCar?.let {
            "${it.brand} ${it.model} · ${it.licensePlate}"
        } ?: "Автомобиль не найден"
    }

    // Если автомобиль удалили, а он был выбран
    // для статистики, возвращаемся к общему виду.
    LaunchedEffect(selectedCarId, cars) {

        if (
            selectedCarId != null &&
            cars.none { it.id == selectedCarId }
        ) {
            viewModel.selectCar(null)
        }
    }

    BackHandler(
        enabled = !showCustomPeriodDialog
    ) {
        onBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        topBar = {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),

                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                TextButton(
                    onClick = onBack
                ) {
                    Text("← Назад к автомобилям")
                }

                Text(
                    text = "Статистика",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Расходы и эксплуатация автомобилей",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp),

            contentPadding = PaddingValues(
                bottom = 32.dp
            )
        ) {

            // -------------------------------------
            // Выбор автомобиля
            // -------------------------------------

            item {

                StatisticsCard {

                    Text(
                        text = "Автомобиль",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        OutlinedButton(
                            onClick = {
                                carMenuExpanded = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(carTitle)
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
                                    viewModel.selectCar(null)
                                    carMenuExpanded = false
                                }
                            )

                            cars.forEach { car ->

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${car.brand} ${car.model} " +
                                                    "· ${car.licensePlate}"
                                        )
                                    },
                                    onClick = {
                                        viewModel.selectCar(car.id)
                                        carMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // -------------------------------------
            // Выбор периода
            // -------------------------------------

            item {

                StatisticsCard {

                    Text(
                        text = "Период",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Две строки кнопок, чтобы они
                    // помещались на экране Pixel 7.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        StatisticsPeriodButton(
                            text = "Месяц",
                            selected = periodOption == 0,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                periodOption = 0
                                viewModel.selectCurrentMonth()
                            }
                        )

                        StatisticsPeriodButton(
                            text = "Квартал",
                            selected = periodOption == 1,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                periodOption = 1
                                viewModel.selectCurrentQuarter()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        StatisticsPeriodButton(
                            text = "Год",
                            selected = periodOption == 2,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                periodOption = 2
                                viewModel.selectCurrentYear()
                            }
                        )

                        StatisticsPeriodButton(
                            text = "Свой период",
                            selected = periodOption == 3,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showCustomPeriodDialog = true
                            }
                        )
                    }

                    Text(
                        text = "С ${formatStatisticsDate(selectedPeriod.startDate)} " +
                                "по ${formatStatisticsDate(selectedPeriod.endDate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // -------------------------------------
            // Сводные показатели
            // -------------------------------------

            item {

                StatisticsCard {

                    Text(
                        text = "Общие показатели",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider()

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        StatisticsValueTile(
                            title = "Все расходы",
                            value = formatStatisticsMoney(
                                statistics.totalExpenses
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        StatisticsValueTile(
                            title = "Средний расход",
                            value = statistics.averageConsumption?.let {
                                "${formatStatisticsNumber(it)} л/100 км"
                            } ?: "Нет данных",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        StatisticsValueTile(
                            title = "Пробег по записям",
                            value =
                                "${statistics.observedDistanceKm} км",
                            modifier = Modifier.weight(1f)
                        )

                        StatisticsValueTile(
                            title = "Заправки / ТО",
                            value =
                                "${statistics.refuelingCount} / " +
                                        "${statistics.maintenanceCount}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider()

                    StatisticsInfoRow(
                        label = "Расходы на топливо",
                        value = formatStatisticsMoney(
                            statistics.fuelExpenses
                        )
                    )

                    StatisticsInfoRow(
                        label = "Расходы на ТО и ремонты",
                        value = formatStatisticsMoney(
                            statistics.maintenanceExpenses
                        )
                    )

                    StatisticsInfoRow(
                        label = "Пробег для расчёта расхода",
                        value =
                            "${statistics.consumptionDistanceKm} км"
                    )
                }
            }

            // -------------------------------------
            // Помесячные расходы
            // -------------------------------------


// -------------------------------------
// График расходов по месяцам
// -------------------------------------

            item {

                StatisticsCard {

                    Text(
                        text = "Расходы по месяцам",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider()

                    StatisticsExpensesChart(
                        months = statistics.monthlyExpenses,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Под графиком оставляем таблицу.
                    // По ней удобно проверять точные суммы.

                    Text(
                        text = "Расходы по категориям",
                        style = MaterialTheme.typography.titleMedium
                    )

                    statistics.monthlyExpenses.forEach { month ->

                        StatisticsMonthlyRow(month)

                        HorizontalDivider()
                    }
                }
            }


            // -------------------------------------
            // Интервалы расхода топлива
            // -------------------------------------


// -------------------------------------
// График расхода топлива
// -------------------------------------

            item {

                StatisticsCard {

                    Text(
                        text = "Динамика расхода топлива",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider()

                    StatisticsConsumptionChart(
                        points = statistics.consumptionPoints,
                        cars = cars,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Под графиком показываем значения
                    // рассчитанных интервалов.

                    if (statistics.consumptionPoints.isNotEmpty()) {

                        Text(
                            text = "Рассчитанные интервалы",
                            style = MaterialTheme.typography.titleMedium
                        )

                        statistics.consumptionPoints.forEach { point ->

                            val carLabel = cars.find {
                                it.id == point.carId
                            }?.let {
                                "${it.brand} ${it.model}"
                            } ?: "Автомобиль"

                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {

                                Text(
                                    text = carLabel,
                                    fontWeight = FontWeight.Medium
                                )

                                Text(
                                    text = "${point.date} · " +
                                            "${point.distanceKm} км",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )

                                Text(
                                    text = "${formatStatisticsNumber(point.consumptionPer100Km)} " +
                                            "л/100 км",
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            HorizontalDivider()
                        }
                    }
                }
            }

        }
    }

    // -----------------------------------------
    // Диалог произвольного периода
    // -----------------------------------------

    if (showCustomPeriodDialog) {

        StatisticsCustomPeriodDialog(
            currentPeriod = selectedPeriod,

            onDismiss = {
                showCustomPeriodDialog = false
            },

            onConfirm = { start, end ->

                viewModel.selectCustomPeriod(
                    startDate = start,
                    endDate = end
                )

                periodOption = 3
                showCustomPeriodDialog = false
            }
        )
    }
}

// -------------------------------------------------
// Карточка раздела
// -------------------------------------------------

@Composable
private fun StatisticsCard(
    content: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),

            verticalArrangement = Arrangement.spacedBy(12.dp),

            content = content
        )
    }
}

// -------------------------------------------------
// Кнопка периода
// -------------------------------------------------

@Composable
private fun StatisticsPeriodButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {

    if (selected) {

        Button(
            onClick = onClick,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            Text(
                text = text,
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium
            )
        }

    } else {

        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            Text(
                text = text,
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

// -------------------------------------------------
// Карточка одного показателя
// -------------------------------------------------

@Composable
private fun StatisticsValueTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),

            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

// -------------------------------------------------
// Строка показателя
// -------------------------------------------------

@Composable
private fun StatisticsInfoRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = value,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// -------------------------------------------------
// Расходы одного месяца
// -------------------------------------------------

@Composable
private fun StatisticsMonthlyRow(
    month: MonthlyExpenses
) {

    val formatter = remember {
        DateTimeFormatter.ofPattern(
            "LLLL yyyy",
            Locale("ru", "RU")
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        Text(
            text = month.month.format(formatter),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        StatisticsInfoRow(
            label = "Топливо",
            value = formatStatisticsMoney(month.fuelExpenses)
        )

        StatisticsInfoRow(
            label = "ТО и ремонты",
            value = formatStatisticsMoney(month.maintenanceExpenses)
        )

        StatisticsInfoRow(
            label = "Всего",
            value = formatStatisticsMoney(month.totalExpenses)
        )
    }
}

// -------------------------------------------------
// Диалог ввода произвольного периода
// -------------------------------------------------

@Composable
private fun StatisticsCustomPeriodDialog(
    currentPeriod: StatisticsPeriod,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit
) {

    var startText by remember(currentPeriod) {
        mutableStateOf(currentPeriod.startDate.toString())
    }

    var endText by remember(currentPeriod) {
        mutableStateOf(currentPeriod.endDate.toString())
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text("Выбрать период")
        },

        text = {

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    text = "Укажи начало и конец периода " +
                            "в формате ГГГГ-ММ-ДД.",
                    style = MaterialTheme.typography.bodyMedium
                )

                OutlinedTextField(
                    value = startText,
                    onValueChange = {
                        startText = it
                        errorMessage = ""
                    },
                    label = {
                        Text("Дата начала")
                    },
                    placeholder = {
                        Text("2026-11-01")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = endText,
                    onValueChange = {
                        endText = it
                        errorMessage = ""
                    },
                    label = {
                        Text("Дата окончания")
                    },
                    placeholder = {
                        Text("2026-11-30")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage.isNotEmpty()) {

                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },

        confirmButton = {

            Button(
                onClick = {

                    val start = try {
                        LocalDate.parse(startText.trim())
                    } catch (e: DateTimeParseException) {
                        null
                    }

                    val end = try {
                        LocalDate.parse(endText.trim())
                    } catch (e: DateTimeParseException) {
                        null
                    }

                    errorMessage = when {

                        start == null ->
                            "Неверная дата начала"

                        end == null ->
                            "Неверная дата окончания"

                        end.isBefore(start) ->
                            "Дата окончания раньше начала"

                        else -> ""
                    }

                    if (
                        errorMessage.isEmpty() &&
                        start != null &&
                        end != null
                    ) {
                        onConfirm(start, end)
                    }
                }
            ) {
                Text("Применить")
            }
        },

        dismissButton = {

            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

// -------------------------------------------------
// Форматирование значений
// -------------------------------------------------

private fun formatStatisticsMoney(
    value: Double
): String {

    return String.format(
        Locale("ru", "RU"),
        "%,.2f ₽",
        value
    )
}

private fun formatStatisticsNumber(
    value: Double
): String {

    return String.format(
        Locale("ru", "RU"),
        "%.2f",
        value
    )
}

private fun formatStatisticsDate(
    date: LocalDate
): String {

    return date.format(
        DateTimeFormatter.ofPattern("dd.MM.yyyy")
    )
}
