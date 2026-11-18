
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

import com.example.autolog.data.model.Car
import com.example.autolog.ui.viewmodel.CarViewModel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CarListScreen(
    viewModel: CarViewModel
) {

    // Получаем список автомобилей из Room.
    val cars by viewModel.cars.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // ID автомобиля, карточка которого открыта.
    var selectedCarId by remember {
        mutableStateOf<Long?>(null)
    }

    // Выбранный автомобиль.
    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    // Показываем ли историю заправок.
    var showRefuelings by remember {
        mutableStateOf(false)
    }

    // НОВОЕ: показываем ли историю обслуживания.
    var showMaintenance by remember {
        mutableStateOf(false)
    }

    // Открыта ли форма добавления автомобиля.
    var showAddForm by remember {
        mutableStateOf(false)
    }

    // Автомобиль, который редактируется.
    var editingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Автомобиль, который пользователь хочет удалить.
    var deletingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Выполняется ли удаление.
    var isDeleting by remember {
        mutableStateOf(false)
    }

    // Ошибка удаления.
    var deleteError by remember {
        mutableStateOf("")
    }

    // Если выбранный автомобиль был удалён,
    // закрываем связанные с ним экраны.
    LaunchedEffect(selectedCarId, selectedCar, cars) {

        if (
            selectedCarId != null &&
            selectedCar == null
        ) {
            selectedCarId = null
            showRefuelings = false
            showMaintenance = false
        }
    }

    // Обработка системной кнопки "Назад"
    // на экране информации об автомобиле.
    BackHandler(
        enabled =
            selectedCar != null &&
                    !showRefuelings &&
                    !showMaintenance &&
                    !showAddForm &&
                    editingCar == null &&
                    deletingCar == null
    ) {

        selectedCarId = null
    }

    // -------------------------------------------
    // Выбор отображаемого экрана.
    // -------------------------------------------

    when {

        // НОВОЕ: история технического обслуживания.
        selectedCar != null && showMaintenance -> {

            MaintenanceHistoryRoute(
                car = selectedCar,

                onBack = {
                    showMaintenance = false
                }
            )
        }

        // История заправок.
        selectedCar != null && showRefuelings -> {

            RefuelingHistoryRoute(
                car = selectedCar,

                onBack = {
                    showRefuelings = false
                }
            )
        }

        // Подробная информация об автомобиле.
        selectedCar != null -> {

            CarDetailScreen(
                car = selectedCar,

                onBack = {
                    selectedCarId = null
                    showRefuelings = false
                    showMaintenance = false
                },

                onEdit = {
                    editingCar = selectedCar
                },

                onDelete = {
                    deleteError = ""
                    deletingCar = selectedCar
                },

                onRefuelings = {
                    showMaintenance = false
                    showRefuelings = true
                },

                // НОВОЕ: переход в историю обслуживания.
                onMaintenance = {
                    showRefuelings = false
                    showMaintenance = true
                }
            )
        }

        // Основной список автомобилей.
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
                            style =
                                MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = "Выберите автомобиль " +
                                    "или добавьте новый",
                            style = MaterialTheme.typography.bodyMedium,
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Автомобилей: ${cars.size} / 10",
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },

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
                            style =
                                MaterialTheme.typography.headlineMedium,
                            color =
                                MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

            ) { paddingValues ->

                if (cars.isEmpty()) {

                    // Список автомобилей пока пуст.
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
                                    style =
                                        MaterialTheme.typography.displayMedium
                                )

                                Text(
                                    text = "Автомобилей пока нет",
                                    style =
                                        MaterialTheme.typography.titleLarge,
                                    color =
                                        MaterialTheme.colorScheme.onSurface
                                )

                                Text(
                                    text = "Нажмите +, чтобы добавить " +
                                            "первый автомобиль.",
                                    color =
                                        MaterialTheme.colorScheme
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

                    // Список сохранённых автомобилей.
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

    // -------------------------------------------
    // Добавление автомобиля.
    // -------------------------------------------

    if (showAddForm) {

        CarFormScreen(
            existingCars = cars,

            onSave = { car ->

                // Существующая логика сохранения.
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

    // -------------------------------------------
    // Редактирование автомобиля.
    // -------------------------------------------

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

    // -------------------------------------------
    // Подтверждение удаления автомобиля.
    // -------------------------------------------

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
                        text = "Все связанные заправки " +
                                "и записи обслуживания " +
                                "также будут удалены.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text(
                        text = "Это действие нельзя отменить.",
                        color =
                            MaterialTheme.colorScheme.onSurfaceVariant,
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

                                    // Ждём завершения удаления.
                                    viewModel.deleteCarAwait(car)

                                    // Если удалён открытый автомобиль,
                                    // возвращаемся к общему списку.
                                    if (selectedCarId == car.id) {

                                        selectedCarId = null
                                        showRefuelings = false
                                        showMaintenance = false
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
                            color =
                                MaterialTheme.colorScheme.onError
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

            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

// -------------------------------------------
// Карточка автомобиля в общем списке.
// -------------------------------------------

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

            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Название автомобиля.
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

            // Открыть подробную карточку.
            Button(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth()
            ) {

                Text("Открыть автомобиль")
            }

            // Редактирование и удаление.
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

// -------------------------------------------
// Строка характеристик автомобиля.
// -------------------------------------------

@Composable
private fun AutoLogCarInfoRow(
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
