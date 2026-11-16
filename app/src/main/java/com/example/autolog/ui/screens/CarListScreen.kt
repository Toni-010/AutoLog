
package com.example.autolog.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.autolog.data.model.Car
import com.example.autolog.ui.viewmodel.CarViewModel
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext

@Composable
fun CarListScreen(viewModel: CarViewModel) {

    // Наблюдаем за автомобилями в Room
    val cars by viewModel.cars.collectAsStateWithLifecycle()

    val context = LocalContext.current

    // ID открытого автомобиля
    var selectedCarId by remember {
        mutableStateOf<Long?>(null)
    }

    // Состояния диалоговых окон
    var showAddForm by remember {
        mutableStateOf(false)
    }

    var editingCar by remember {
        mutableStateOf<Car?>(null)
    }

    var deletingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Ищем выбранный автомобиль в актуальном списке
    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    // Обрабатываем системную кнопку "Назад"
    BackHandler(enabled = selectedCar != null) {
        selectedCarId = null
    }

    // Показываем либо детали, либо список
    if (selectedCar != null) {

        CarDetailScreen(
            car = selectedCar,

            onBack = {
                selectedCarId = null
            },

            onEdit = {
                editingCar = selectedCar
            },

            onDelete = {
                deletingCar = selectedCar
            }
        )

    } else {

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,

            floatingActionButton = {

                if (cars.size < 10) {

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
            }
        ) { paddingValues ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
            ) {

                Text(
                    text = "Мои автомобили",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (cars.isEmpty()) {

                    Text(
                        text = "Автомобилей пока нет. Нажмите +.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                } else {

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        items(
                            items = cars,
                            key = { car -> car.id }
                        ) { car ->

                            CarItem(
                                car = car,

                                onOpen = {
                                    selectedCarId = car.id
                                },

                                onEdit = {
                                    editingCar = car
                                },

                                onDelete = {
                                    deletingCar = car
                                }
                            )
                        }
                    }
                }

                if (cars.size >= 10) {

                    Text(
                        text = "Достигнут лимит: 10 автомобилей",
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }


// Диалог добавления автомобиля
    if (showAddForm) {

        CarFormScreen(
            existingCars = cars,

            onSave = { car ->

                // Ожидаем сохранения в Room
                viewModel.saveCar(car)

                // Показываем подтверждение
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



// Диалог редактирования автомобиля
    editingCar?.let { car ->

        CarFormScreen(
            existingCars = cars,
            initialCar = car,

            onSave = { updatedCar ->

                // Ждём завершения обновления в Room
                viewModel.saveCar(updatedCar)

                // Показываем подтверждение
                Toast.makeText(
                    context,
                    "Данные автомобиля обновлены",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                editingCar = null
            }
        )
    }


    // Диалог подтверждения удаления
    deletingCar?.let { car ->

        AlertDialog(
            onDismissRequest = {
                deletingCar = null
            },

            title = {
                Text("Удаление автомобиля")
            },

            text = {
                Text(
                    "Вы действительно хотите удалить " +
                            "${car.brand} ${car.model}? " +
                            "Это действие нельзя отменить."
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {
                        viewModel.deleteCar(car)

                        // Возвращаемся к списку,
                        // если удаляли открытый автомобиль
                        if (selectedCarId == car.id) {
                            selectedCarId = null
                        }

                        deletingCar = null
                    }
                ) {

                    Text(
                        text = "Удалить",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        deletingCar = null
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
fun CarItem(
    car: Car,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(text = "Год выпуска: ${car.year}")

            Text(text = "Госномер: ${car.licensePlate}")

            Text(text = "Пробег: ${car.mileage} км")

            Text(text = "Топливо: ${car.fuelType}")

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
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
