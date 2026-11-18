
package com.example.autolog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car

import com.example.autolog.data.repository.RefuelingRepository
import com.example.autolog.data.repository.MaintenanceRepository

import com.example.autolog.ui.viewmodel.RefuelingViewModel
import com.example.autolog.ui.viewmodel.RefuelingViewModelFactory

import com.example.autolog.ui.viewmodel.MaintenanceViewModel
import com.example.autolog.ui.viewmodel.MaintenanceViewModelFactory

import java.util.Locale

@Composable
fun CarDetailScreen(
    car: Car,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRefuelings: () -> Unit,
    onMaintenance: () -> Unit,
    onReminders: () -> Unit
) {

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // Возврат к списку автомобилей
            TextButton(
                onClick = onBack
            ) {
                Text("← Назад к автомобилям")
            }

            // Марка и модель автомобиля
            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            // Государственный номер
            Text(
                text = car.licensePlate,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ------------------------------------
            // Информация об автомобиле
            // ------------------------------------

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),

                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    Text(
                        text = "Информация об автомобиле",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider()

                    CarDetailInfoRow(
                        label = "Марка",
                        value = car.brand
                    )

                    CarDetailInfoRow(
                        label = "Модель",
                        value = car.model
                    )

                    CarDetailInfoRow(
                        label = "Год выпуска",
                        value = car.year.toString()
                    )

                    CarDetailInfoRow(
                        label = "Госномер",
                        value = car.licensePlate
                    )

                    CarDetailInfoRow(
                        label = "Пробег",
                        value = "${car.mileage} км"
                    )

                    CarDetailInfoRow(
                        label = "Тип топлива",
                        value = car.fuelType
                    )
                }
            }

            // ------------------------------------
            // Статистика автомобиля
            // ------------------------------------

            CarStatisticsSection(
                carId = car.id
            )

            // ------------------------------------
            // Кнопки перехода к журналам
            // ------------------------------------

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // История заправок
                Button(
                    onClick = onRefuelings,
                    modifier = Modifier.fillMaxWidth(),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("⛽ История заправок")
                }

                // История технического обслуживания
                Button(
                    onClick = onMaintenance,
                    modifier = Modifier.fillMaxWidth(),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("🔧 История обслуживания")
                }


                // Переход к напоминаниям автомобиля
                Button(
                    onClick = onReminders,
                    modifier = Modifier.fillMaxWidth(),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("🔔 Напоминания")
                }


                // Редактирование и удаление автомобиля
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Button(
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
}

// ---------------------------------------------------
// Статистика автомобиля из Room
// ---------------------------------------------------

@Composable
private fun CarStatisticsSection(
    carId: Long
) {

    val context = LocalContext.current

    // Получаем общий экземпляр базы данных
    val database = remember(context) {
        AutoLogDatabase.getDatabase(context)
    }

    // ------------------------------------
    // Repository для заправок
    // ------------------------------------

    val refuelingRepository = remember(database) {
        RefuelingRepository(
            database = database,
            refuelingDao = database.refuelingDao()
        )
    }

    // Factory для статистики заправок
    val refuelingFactory = remember(
        refuelingRepository,
        carId
    ) {
        RefuelingViewModelFactory(
            repository = refuelingRepository,
            carId = carId
        )
    }

    // ViewModel заправок выбранного автомобиля
    val refuelingViewModel: RefuelingViewModel = viewModel(
        key = "car_detail_refuelings_$carId",
        factory = refuelingFactory
    )

    // Список заправок
    val refuelings by refuelingViewModel.refuelings
        .collectAsStateWithLifecycle()

    // Средний расход топлива
    val consumption by refuelingViewModel.fuelConsumption
        .collectAsStateWithLifecycle()

    // Общие расходы на топливо
    val totalFuelExpenses = refuelings.sumOf {
        it.totalCost
    }

    // ------------------------------------
    // НОВОЕ: Repository для обслуживания
    // ------------------------------------

    val maintenanceRepository = remember(database) {
        MaintenanceRepository(
            database = database,
            maintenanceDao = database.maintenanceDao()
        )
    }

    // Factory для статистики обслуживания
    val maintenanceFactory = remember(
        maintenanceRepository,
        carId
    ) {
        MaintenanceViewModelFactory(
            repository = maintenanceRepository,
            carId = carId
        )
    }

    // НОВОЕ: ViewModel обслуживания автомобиля
    val maintenanceViewModel: MaintenanceViewModel = viewModel(
        key = "car_detail_maintenance_$carId",
        factory = maintenanceFactory
    )

    // НОВОЕ: список работ по обслуживанию
    val maintenanceRecords by maintenanceViewModel
        .maintenanceRecords
        .collectAsStateWithLifecycle()

    // НОВОЕ: общие затраты на обслуживание
    val totalMaintenanceExpenses by maintenanceViewModel
        .totalExpenses
        .collectAsStateWithLifecycle()

    // ------------------------------------
    // Форматируем значения для интерфейса
    // ------------------------------------

    val averageConsumptionText =
        consumption.averageConsumption?.let { value ->

            String.format(
                Locale("ru", "RU"),
                "%.2f",
                value
            )

        } ?: "Нет данных"

    val fuelExpensesText = formatCarRubles(
        totalFuelExpenses
    )

    val maintenanceExpensesText = formatCarRubles(
        totalMaintenanceExpenses
    )

    // ------------------------------------
    // Карточка статистики
    // ------------------------------------

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Text(
                text = "Статистика автомобиля",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            HorizontalDivider()

            // Средний расход и расходы на топливо
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                CarStatisticTile(
                    title = "Средний расход",
                    value = averageConsumptionText,

                    unit = if (
                        consumption.averageConsumption != null
                    ) {
                        "л/100 км"
                    } else {
                        ""
                    },

                    modifier = Modifier.weight(1f)
                )

                CarStatisticTile(
                    title = "Расходы на топливо",
                    value = fuelExpensesText,
                    unit = "За все заправки",
                    modifier = Modifier.weight(1f)
                )
            }

            // ------------------------------------
            // НОВОЕ: расходы на обслуживание
            // ------------------------------------

            CarStatisticTile(
                title = "Расходы на обслуживание",
                value = maintenanceExpensesText,
                unit = "За всю историю обслуживания",
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            // Количество заправок
            CarDetailInfoRow(
                label = "Всего заправок",
                value = refuelings.size.toString()
            )

            // Количество рассчитанных интервалов
            CarDetailInfoRow(
                label = "Интервалов расхода",
                value = consumption.intervals.size.toString()
            )

            // НОВОЕ: количество записей ТО
            CarDetailInfoRow(
                label = "Записей обслуживания",
                value = maintenanceRecords.size.toString()
            )
        }
    }
}

// ---------------------------------------------------
// Карточка одного статистического показателя
// ---------------------------------------------------

@Composable
private fun CarStatisticTile(
    title: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),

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
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )

            if (unit.isNotEmpty()) {

                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------
// Строка информации об автомобиле
// ---------------------------------------------------

@Composable
private fun CarDetailInfoRow(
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
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// ---------------------------------------------------
// Форматирование денежных значений
// ---------------------------------------------------

private fun formatCarRubles(
    value: Double
): String {

    return String.format(
        Locale("ru", "RU"),
        "%,.2f ₽",
        value
    )
}
