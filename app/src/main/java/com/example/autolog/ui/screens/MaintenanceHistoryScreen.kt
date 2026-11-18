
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
import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.repository.MaintenanceRepository
import com.example.autolog.ui.viewmodel.MaintenanceViewModel
import com.example.autolog.ui.viewmodel.MaintenanceViewModelFactory

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import java.util.Locale

@Composable
fun MaintenanceHistoryScreen(
    car: Car,
    viewModel: MaintenanceViewModel,
    onBack: () -> Unit
) {

    val records by viewModel.maintenanceRecords
        .collectAsStateWithLifecycle()

    val totalExpenses by viewModel.totalExpenses
        .collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAddForm by remember(car.id) {
        mutableStateOf(false)
    }

    var editingMaintenance by remember(car.id) {
        mutableStateOf<Maintenance?>(null)
    }

    var deletingMaintenance by remember(car.id) {
        mutableStateOf<Maintenance?>(null)
    }

    var isDeleting by remember {
        mutableStateOf(false)
    }

    var deleteError by remember {
        mutableStateOf("")
    }

    // Фильтр по типу обслуживания.
    var selectedCategory by remember(car.id) {
        mutableStateOf("Все работы")
    }

    var filterMenuExpanded by remember {
        mutableStateOf(false)
    }

    // Фильтруем только отображение.
    // Исходные данные Room не изменяются.
    val filteredRecords = remember(
        records,
        selectedCategory
    ) {

        if (selectedCategory == "Все работы") {
            records
        } else {
            records.filter {
                it.category == selectedCategory
            }
        }
    }

    BackHandler(
        enabled = !showAddForm &&
                editingMaintenance == null &&
                deletingMaintenance == null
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
                    onClick = onBack,
                    enabled = !showAddForm &&
                            editingMaintenance == null &&
                            deletingMaintenance == null
                ) {
                    Text("← Назад к автомобилю")
                }

                Text(
                    text = "История обслуживания",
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
        },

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
        }

    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),

            verticalArrangement = Arrangement.spacedBy(12.dp),

            contentPadding = PaddingValues(
                bottom = 96.dp
            )
        ) {

            // Количество записей и общие расходы.
            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    MaintenanceStatCard(
                        title = "Всего работ",
                        value = records.size.toString(),
                        modifier = Modifier.weight(1f)
                    )

                    MaintenanceStatCard(
                        title = "Общие расходы",
                        value = formatMaintenanceRubles(
                            totalExpenses
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Фильтрация по типу работ.
            item {

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Text(
                        text = "Фильтр по типу работ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        OutlinedButton(
                            onClick = {
                                filterMenuExpanded = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedCategory)
                        }

                        DropdownMenu(
                            expanded = filterMenuExpanded,
                            onDismissRequest = {
                                filterMenuExpanded = false
                            }
                        ) {

                            val options = listOf(
                                "Все работы"
                            ) + MaintenanceRepository.CATEGORIES

                            options.forEach { option ->

                                DropdownMenuItem(
                                    text = {
                                        Text(option)
                                    },
                                    onClick = {
                                        selectedCategory = option
                                        filterMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {

                Text(
                    text = "Записи обслуживания",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Если у автомобиля ещё нет записей.
            if (records.isEmpty()) {

                item {

                    MaintenanceEmptyState(
                        message = "Обслуживания пока нет",
                        description =
                            "Нажмите +, чтобы добавить " +
                                    "первую запись."
                    )
                }

            } else if (filteredRecords.isEmpty()) {

                item {

                    MaintenanceEmptyState(
                        message = "Ничего не найдено",
                        description =
                            "Для выбранного типа работ " +
                                    "записей пока нет."
                    )
                }

            } else {

                items(
                    items = filteredRecords,
                    key = { it.id }
                ) { maintenance ->

                    MaintenanceRecordCard(
                        maintenance = maintenance,

                        onEdit = {
                            editingMaintenance = maintenance
                        },

                        onDelete = {
                            deleteError = ""
                            deletingMaintenance = maintenance
                        }
                    )
                }
            }
        }
    }

    // Форма добавления.
    if (showAddForm) {

        MaintenanceFormScreen(
            car = car,

            onSave = { maintenance ->

                viewModel.saveMaintenance(maintenance)

                Toast.makeText(
                    context,
                    "Обслуживание добавлено",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                showAddForm = false
            }
        )
    }

    // Форма редактирования.
    editingMaintenance?.let { maintenance ->

        MaintenanceFormScreen(
            car = car,
            initialMaintenance = maintenance,

            onSave = { updatedMaintenance ->

                viewModel.saveMaintenance(updatedMaintenance)

                Toast.makeText(
                    context,
                    "Обслуживание обновлено",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                editingMaintenance = null
            }
        )
    }

    // Подтверждение удаления.
    deletingMaintenance?.let { maintenance ->

        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    deletingMaintenance = null
                    deleteError = ""
                }
            },

            title = {
                Text("Удаление обслуживания")
            },

            text = {

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = "Удалить запись «" +
                                maintenance.category +
                                "» от ${maintenance.date}?"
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

                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),

                    onClick = {

                        if (!isDeleting) {

                            isDeleting = true
                            deleteError = ""

                            scope.launch {

                                try {

                                    viewModel.deleteMaintenance(
                                        maintenance
                                    )

                                    deletingMaintenance = null

                                    Toast.makeText(
                                        context,
                                        "Запись удалена",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка удаления ТО",
                                        e
                                    )

                                    deleteError =
                                        "Не удалось удалить запись. " +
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
                    onClick = {
                        deletingMaintenance = null
                        deleteError = ""
                    },
                    enabled = !isDeleting
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

// ----------------------------------------
// Карточка статистики.
// ----------------------------------------

@Composable
private fun MaintenanceStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,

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

// ----------------------------------------
// Карточка одной работы.
// ----------------------------------------

@Composable
private fun MaintenanceRecordCard(
    maintenance: Maintenance,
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

            Text(
                text = maintenance.category,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            HorizontalDivider()

            MaintenanceInfoRow(
                label = "Дата",
                value = maintenance.date
            )

            MaintenanceInfoRow(
                label = "Пробег",
                value = "${maintenance.mileage} км"
            )

            MaintenanceInfoRow(
                label = "СТО",
                value = maintenance.serviceName
            )

            if (maintenance.comment.isNotBlank()) {

                Text(
                    text = "Комментарий",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = maintenance.comment,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider()

            MaintenanceInfoRow(
                label = "Стоимость",
                value = formatMaintenanceRubles(
                    maintenance.cost
                )
            )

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

// ----------------------------------------
// Общая строка с информацией.
// ----------------------------------------

@Composable
private fun MaintenanceInfoRow(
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

// ----------------------------------------
// Пустое состояние списка.
// ----------------------------------------

@Composable
private fun MaintenanceEmptyState(
    message: String,
    description: String
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),

            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                text = "🔧",
                style = MaterialTheme.typography.displayMedium
            )

            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ----------------------------------------
// Форматируем сумму в рублях.
// ----------------------------------------

private fun formatMaintenanceRubles(
    value: Double
): String {

    return String.format(
        Locale("ru", "RU"),
        "%,.2f ₽",
        value
    )
}

// ----------------------------------------
// Подключение истории обслуживания к Room.
// ----------------------------------------

@Composable
fun MaintenanceHistoryRoute(
    car: Car,
    onBack: () -> Unit
) {

    val context = LocalContext.current

    val database = remember(context) {
        AutoLogDatabase.getDatabase(context)
    }

    val repository = remember(database) {
        MaintenanceRepository(
            database = database,
            maintenanceDao = database.maintenanceDao()
        )
    }

    val factory = remember(repository, car.id) {
        MaintenanceViewModelFactory(
            repository = repository,
            carId = car.id
        )
    }

    val maintenanceViewModel: MaintenanceViewModel = viewModel(
        key = "maintenance_${car.id}",
        factory = factory
    )

    MaintenanceHistoryScreen(
        car = car,
        viewModel = maintenanceViewModel,
        onBack = onBack
    )
}
