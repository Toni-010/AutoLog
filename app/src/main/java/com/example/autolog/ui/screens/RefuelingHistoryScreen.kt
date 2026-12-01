
package com.example.autolog.ui.screens

import android.util.Log
import android.widget.Toast

import androidx.activity.compose.BackHandler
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Refueling
import com.example.autolog.data.repository.RefuelingRepository
import com.example.autolog.domain.calculator.ConsumptionInterval
import com.example.autolog.domain.calculator.FuelConsumptionResult
import com.example.autolog.ui.viewmodel.RefuelingViewModel
import com.example.autolog.ui.viewmodel.RefuelingViewModelFactory

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import java.util.Locale

@Composable
fun RefuelingHistoryScreen(
    car: Car,
    viewModel: RefuelingViewModel,
    onBack: () -> Unit
) {

    // Получаем историю заправок из Room.
    val refuelings by viewModel.refuelings
        .collectAsStateWithLifecycle()

    // Получаем рассчитанный расход топлива.
    val consumption by viewModel.fuelConsumption
        .collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Состояния формы добавления и редактирования.
    var showAddForm by remember(car.id) {
        mutableStateOf(false)
    }

    var editingRefueling by remember(car.id) {
        mutableStateOf<Refueling?>(null)
    }

    // Состояния удаления.
    var deletingRefueling by remember(car.id) {
        mutableStateOf<Refueling?>(null)
    }

    var isDeleting by remember {
        mutableStateOf(false)
    }

    var deleteError by remember {
        mutableStateOf("")
    }

    // Системная кнопка "Назад".
    // Если открыта форма, её закрытие обрабатывает Dialog.
    BackHandler(
        enabled = !showAddForm &&
                editingRefueling == null &&
                deletingRefueling == null
    ) {
        onBack()
    }

    // Расходы за все заправки автомобиля.
    val totalExpenses = refuelings.sumOf {
        it.totalCost
    }

    // ============================================
    // Последний рассчитанный интервал расхода.
    //
    // Выбираем по дате окончания, а не по
    // позиции в списке, чтобы результат
    // не зависел от порядка сортировки.
    //
    // Даты используются в формате YYYY-MM-DD.
    // ============================================

    val latestInterval = consumption.intervals.maxWithOrNull(
        compareBy<ConsumptionInterval> { it.endDate }
            .thenBy { it.startDate }
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        // Кнопка добавления заправки.
        floatingActionButton = {

            FloatingActionButton(
                onClick = {
                    showAddForm = true
                },
                containerColor = MaterialTheme.colorScheme.primary
            ) {

                Text(
                    text = "+",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        },

        // Верхняя часть экрана.
        topBar = {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Исправление системной шторки Pixel 7.
                    .statusBarsPadding()
                    .padding(16.dp),

                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                TextButton(
                    onClick = onBack,
                    enabled = !showAddForm &&
                            editingRefueling == null &&
                            deletingRefueling == null
                ) {
                    Text("← Назад к автомобилю")
                }

                Text(
                    text = "История заправок",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "${car.brand} ${car.model}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = car.licensePlate,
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

            verticalArrangement = Arrangement.spacedBy(12.dp),

            // Чтобы кнопка + не перекрывала
            // последние карточки списка.
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {

            // ====================================
            // 1. Статистика количества и расходов
            // ====================================

            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    RefuelingStatCard(
                        title = "Всего заправок",
                        value = refuelings.size.toString(),
                        modifier = Modifier.weight(1f)
                    )

                    RefuelingStatCard(
                        title = "Общие расходы",
                        value = formatRubles(totalExpenses),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ====================================
            // 2. Общая статистика расхода топлива
            // ====================================

            item {

                FuelConsumptionSummaryCard(
                    result = consumption
                )
            }

            // ====================================
            // 3. Только последний интервал расхода
            //
            // Раньше здесь выводились все интервалы
            // через items(consumption.intervals).
            //
            // Теперь отображается одна карточка.
            // ====================================

            if (latestInterval != null) {

                item {

                    Text(
                        text = "Последний интервал расхода",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item {

                    ConsumptionIntervalCard(
                        interval = latestInterval
                    )
                }
            }

            // ====================================
            // 4. Заголовок истории
            // ====================================

            item {

                Text(
                    text = "Все заправки",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // ====================================
            // 5. Полная история заправок
            // ====================================

            if (refuelings.isEmpty()) {

                item {
                    EmptyRefuelingState()
                }

            } else {

                items(
                    items = refuelings,
                    key = { refueling -> refueling.id }
                ) { refueling ->

                    RefuelingCard(
                        refueling = refueling,

                        onEdit = {
                            editingRefueling = refueling
                        },

                        onDelete = {
                            deleteError = ""
                            deletingRefueling = refueling
                        }
                    )
                }
            }
        }
    }

    // --------------------------------------------
    // Форма добавления заправки.
    // --------------------------------------------

    if (showAddForm) {

        RefuelingFormScreen(
            car = car,

            onSave = { refueling ->

                viewModel.saveRefueling(refueling)

                Toast.makeText(
                    context,
                    "Заправка успешно добавлена",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                showAddForm = false
            }
        )
    }

    // --------------------------------------------
    // Форма редактирования заправки.
    // --------------------------------------------

    editingRefueling?.let { refueling ->

        RefuelingFormScreen(
            car = car,
            initialRefueling = refueling,

            onSave = { updatedRefueling ->

                viewModel.saveRefueling(updatedRefueling)

                Toast.makeText(
                    context,
                    "Заправка успешно обновлена",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                editingRefueling = null
            }
        )
    }

    // --------------------------------------------
    // Диалог удаления заправки.
    // --------------------------------------------

    deletingRefueling?.let { refueling ->

        AlertDialog(

            onDismissRequest = {
                if (!isDeleting) {
                    deletingRefueling = null
                    deleteError = ""
                }
            },

            title = {
                Text("Удаление заправки")
            },

            text = {

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = "Вы действительно хотите удалить " +
                                "заправку от ${refueling.date}?"
                    )

                    Text(
                        text = "Это действие нельзя отменить.",
                        color = MaterialTheme.colorScheme.error,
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

                    onClick = {

                        if (!isDeleting) {

                            isDeleting = true
                            deleteError = ""

                            scope.launch {

                                try {

                                    // Ждём удаления из Room.
                                    viewModel.deleteRefueling(refueling)

                                    // Закрываем только после успеха.
                                    deletingRefueling = null

                                    Toast.makeText(
                                        context,
                                        "Заправка успешно удалена",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка удаления заправки",
                                        e
                                    )

                                    deleteError =
                                        "Не удалось удалить заправку. " +
                                                "Попробуйте ещё раз."

                                } finally {

                                    isDeleting = false
                                }
                            }
                        }
                    },

                    colors = ButtonDefaults.buttonColors(
                        containerColor =
                            MaterialTheme.colorScheme.error,

                        contentColor =
                            MaterialTheme.colorScheme.onError
                    )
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
                        deletingRefueling = null
                        deleteError = ""
                    }
                ) {
                    Text("Отмена")
                }
            },

            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

// --------------------------------------------
// Карточка количества заправок и расходов.
// --------------------------------------------

@Composable
private fun RefuelingStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

// --------------------------------------------
// Общая статистика расхода топлива.
// --------------------------------------------

@Composable
private fun FuelConsumptionSummaryCard(
    result: FuelConsumptionResult
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                text = "Средний расход топлива",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            HorizontalDivider()

            // Если расчёт пока невозможен.
            if (result.averageConsumption == null) {

                Text(
                    text = "Недостаточно данных для расчёта",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Для расчёта нужны минимум две " +
                            "полные заправки с положительной " +
                            "разницей пробега.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

            } else {

                Text(
                    text = formatConsumption(
                        result.averageConsumption
                    ) + " л/100 км",

                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )

                HorizontalDivider()

                RefuelingInfoRow(
                    label = "Расчётный пробег",
                    value = "${result.totalDistanceKm} км"
                )

                RefuelingInfoRow(
                    label = "Учтено топлива",
                    value = "${formatNumber(result.totalFuelLiters)} л"
                )

                RefuelingInfoRow(
                    label = "Интервалов расчёта",
                    value = result.intervals.size.toString()
                )
            }
        }
    }
}

// --------------------------------------------
// Карточка расхода за один интервал.
// Теперь вызывается только для последнего.
// --------------------------------------------

@Composable
private fun ConsumptionIntervalCard(
    interval: ConsumptionInterval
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            Text(
                text = "${interval.startDate} — ${interval.endDate}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            RefuelingInfoRow(
                label = "Расстояние",
                value = "${interval.distanceKm} км"
            )

            RefuelingInfoRow(
                label = "Топливо",
                value = "${formatNumber(interval.fuelLiters)} л"
            )

            HorizontalDivider()

            RefuelingInfoRow(
                label = "Средний расход",
                value = formatConsumption(
                    interval.consumptionPer100Km
                ) + " л/100 км"
            )
        }
    }
}

// --------------------------------------------
// Пустое состояние истории.
// --------------------------------------------

@Composable
private fun EmptyRefuelingState() {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),

            horizontalAlignment = Alignment.CenterHorizontally,

            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                text = "⛽",
                style = MaterialTheme.typography.displayMedium
            )

            Text(
                text = "Заправок пока нет",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Нажмите +, чтобы добавить первую " +
                        "заправку автомобиля.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// --------------------------------------------
// Карточка одной заправки.
// --------------------------------------------

@Composable
private fun RefuelingCard(
    refueling: Refueling,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "⛽ ${refueling.date}",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = refueling.fuelType,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Полный или частичный бак.
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
            ) {

                Text(
                    text = if (refueling.isFullTank) {
                        "✓ Полный бак"
                    } else {
                        "Частичная заправка"
                    },

                    color = if (refueling.isFullTank) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },

                    style = MaterialTheme.typography.bodySmall,

                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 6.dp
                    )
                )
            }

            HorizontalDivider()

            RefuelingInfoRow(
                label = "Количество",
                value = "${formatNumber(refueling.liters)} л"
            )

            RefuelingInfoRow(
                label = "Цена за литр",
                value = "${formatNumber(refueling.pricePerLiter)} ₽"
            )

            RefuelingInfoRow(
                label = "Пробег",
                value = "${refueling.mileage} км"
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Стоимость",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = formatRubles(refueling.totalCost),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            // Редактирование и удаление.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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

// --------------------------------------------
// Строка с характеристикой или показателем.
// --------------------------------------------

@Composable
private fun RefuelingInfoRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// --------------------------------------------
// Форматирование значений.
// --------------------------------------------

private fun formatNumber(value: Double): String {

    return String.format(
        Locale("ru", "RU"),
        "%.2f",
        value
    ).trimEnd('0').trimEnd(',')
}

private fun formatRubles(value: Double): String {

    return String.format(
        Locale("ru", "RU"),
        "%,.2f ₽",
        value
    )
}

private fun formatConsumption(value: Double): String {

    return String.format(
        Locale("ru", "RU"),
        "%.2f",
        value
    )
}

// --------------------------------------------
// Подключение экрана к Room.
// --------------------------------------------

@Composable
fun RefuelingHistoryRoute(
    car: Car,
    onBack: () -> Unit
) {

    val context = LocalContext.current

    val database = remember(context) {
        AutoLogDatabase.getDatabase(context)
    }

    val repository = remember(database) {
        RefuelingRepository(
            database = database,
            refuelingDao = database.refuelingDao()
        )
    }

    val factory = remember(repository, car.id) {
        RefuelingViewModelFactory(
            repository = repository,
            carId = car.id
        )
    }

    val refuelingViewModel: RefuelingViewModel = viewModel(
        key = "refueling_${car.id}",
        factory = factory
    )

    RefuelingHistoryScreen(
        car = car,
        viewModel = refuelingViewModel,
        onBack = onBack
    )
}
