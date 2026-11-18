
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
import com.example.autolog.ui.viewmodel.RefuelingViewModel
import com.example.autolog.ui.viewmodel.RefuelingViewModelFactory

import java.util.Locale

@Composable
fun CarDetailScreen(
    car: Car,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRefuelings: () -> Unit
) {

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // Кнопка возврата к списку автомобилей
            TextButton(
                onClick = onBack
            ) {
                Text("← Назад к автомобилям")
            }

            // Марка и модель
            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            // Госномер
            Text(
                text = car.licensePlate,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // --------------------------------------
            // Информация об автомобиле
            // --------------------------------------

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

            // --------------------------------------
            // НОВОЕ: настоящая статистика из Room
            // --------------------------------------

            CarStatisticsSection(
                carId = car.id
            )

            // --------------------------------------
            // Управление автомобилем
            // --------------------------------------

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // Переход к истории заправок
                Button(
                    onClick = onRefuelings,
                    modifier = Modifier.fillMaxWidth(),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("⛽ История заправок")
                }

                // Редактирование и удаление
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

// -------------------------------------------------
// НОВОЕ: статистика выбранного автомобиля
// -------------------------------------------------

@Composable
private fun CarStatisticsSection(
    carId: Long
) {

    val context = LocalContext.current

    // Получаем существующую базу Room
    val database = remember(context) {
        AutoLogDatabase.getDatabase(context)
    }

    // Создаём Repository заправок
    val repository = remember(database) {
        RefuelingRepository(
            database = database,
            refuelingDao = database.refuelingDao()
        )
    }

    // Factory для ViewModel нужного автомобиля
    val factory = remember(repository, carId) {
        RefuelingViewModelFactory(
            repository = repository,
            carId = carId
        )
    }

    // Используем уже готовую RefuelingViewModel.
    // Отдельный ключ нужен, чтобы статистика
    // разных автомобилей не смешивалась.
    val statsViewModel: RefuelingViewModel = viewModel(
        key = "car_detail_stats_$carId",
        factory = factory
    )

    // Получаем записи о заправках
    val refuelings by statsViewModel.refuelings
        .collectAsStateWithLifecycle()

    // Получаем автоматически рассчитанный расход
    val consumption by statsViewModel.fuelConsumption
        .collectAsStateWithLifecycle()

    // Сумма расходов на все заправки автомобиля
    val totalFuelExpenses = refuelings.sumOf {
        it.totalCost
    }

    // Если подходящих интервалов нет,
    // показываем "Нет данных", а не нулевой расход.
    val averageConsumptionText =
        consumption.averageConsumption?.let { value ->
            String.format(
                Locale("ru", "RU"),
                "%.2f",
                value
            )
        } ?: "Нет данных"

    // Форматируем расходы в рублях
    val fuelExpensesText = String.format(
        Locale("ru", "RU"),
        "%,.2f ₽",
        totalFuelExpenses
    )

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

            HorizontalDivider()

            // Будущий модуль обслуживания FR-04
            CarDetailInfoRow(
                label = "Расходы на обслуживание",
                value = "Нет данных"
            )
        }
    }
}

// -------------------------------------------------
// НОВОЕ: небольшая карточка показателя
// -------------------------------------------------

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
            containerColor =
                MaterialTheme.colorScheme.surfaceVariant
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

// -------------------------------------------------
// Строка информации об автомобиле
// -------------------------------------------------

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
