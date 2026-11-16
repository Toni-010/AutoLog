
package com.example.autolog.ui.screens

import android.util.Log
import android.widget.Toast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.autolog.data.model.Car
import com.example.autolog.ui.viewmodel.CarViewModel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CarListScreen(viewModel: CarViewModel) {

    // Получаем список автомобилей из Room через ViewModel
    val cars by viewModel.cars.collectAsStateWithLifecycle()

    // Контекст для отображения уведомлений
    val context = LocalContext.current

    // Область выполнения корутин
    val scope = rememberCoroutineScope()

    // ID выбранного автомобиля
    var selectedCarId by remember {
        mutableStateOf<Long?>(null)
    }

    // Открыта ли форма добавления
    var showAddForm by remember {
        mutableStateOf(false)
    }

    // Автомобиль, который редактируем
    var editingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Автомобиль, который удаляем
    var deletingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Состояние удаления
    var isDeleting by remember {
        mutableStateOf(false)
    }

    // Сообщение об ошибке удаления
    var deleteError by remember {
        mutableStateOf("")
    }

    // Находим выбранный автомобиль в актуальном списке
    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    // Обработка системной кнопки "Назад"
    BackHandler(
        enabled = selectedCar != null &&
                editingCar == null &&
                deletingCar == null
    ) {
        selectedCarId = null
    }

    // Показываем подробную информацию или список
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
                deleteError = ""
                deletingCar = selectedCar
            }
        )

    } else {

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,

            // Кнопка добавления автомобиля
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

                Spacer(
                    modifier = Modifier.height(16.dp)
                )

                // Если автомобилей нет
                if (cars.isEmpty()) {

                    Text(
                        text = "Автомобилей пока нет. Нажмите +.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                } else {

                    // Список автомобилей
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
                                    deleteError = ""
                                    deletingCar = car
                                }
                            )
                        }
                    }
                }

                // Максимум 10 автомобилей
                if (cars.size >= 10) {

                    Text(
                        text = "Достигнут лимит: 10 автомобилей",
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }

    // Форма добавления автомобиля
    if (showAddForm) {

        CarFormScreen(
            existingCars = cars,

            onSave = { car ->

                // Ожидаем успешного сохранения в Room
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

    // Форма редактирования автомобиля
    editingCar?.let { car ->

        CarFormScreen(
            existingCars = cars,
            initialCar = car,

            onSave = { updatedCar ->

                // Ожидаем успешного обновления
                viewModel.saveCar(updatedCar)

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

            // Не закрываем диалог во время удаления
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = "Вы действительно хотите удалить " +
                                "${car.brand} ${car.model}?"
                    )

                    Text(
                        text = "Это действие нельзя отменить.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )

                    // Ошибка при удалении
                    if (deleteError.isNotEmpty()) {

                        Text(
                            text = deleteError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },

            // Кнопка "Удалить"
            confirmButton = {

                Button(
                    enabled = !isDeleting,

                    onClick = {

                        // Защита от повторного нажатия
                        if (!isDeleting) {

                            isDeleting = true
                            deleteError = ""

                            scope.launch {

                                try {

                                    // Ожидаем удаления из Room
                                    viewModel.deleteCarAwait(car)

                                    // Если удалён открытый автомобиль,
                                    // возвращаемся к списку
                                    if (selectedCarId == car.id) {
                                        selectedCarId = null
                                    }

                                    // Закрываем окно после успеха
                                    deletingCar = null

                                    // Показываем подтверждение
                                    Toast.makeText(
                                        context,
                                        "Автомобиль успешно удалён",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    // Не скрываем отмену корутины
                                    throw e

                                } catch (e: Exception) {

                                    // Записываем ошибку в Logcat
                                    Log.e(
                                        "AutoLog",
                                        "Ошибка удаления автомобиля",
                                        e
                                    )

                                    // Показываем сообщение пользователю
                                    deleteError =
                                        "Не удалось удалить автомобиль. " +
                                                "Попробуйте ещё раз."

                                } finally {

                                    // Снимаем блокировку
                                    isDeleting = false
                                }
                            }
                        }
                    },

                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {

                    if (isDeleting) {

                        // Индикатор загрузки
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

            // Кнопка "Отмена"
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

// Карточка автомобиля в списке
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

            // Марка и модель
            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            // Информация об автомобиле
            Text(
                text = "Год выпуска: ${car.year}"
            )

            Text(
                text = "Госномер: ${car.licensePlate}"
            )

            Text(
                text = "Пробег: ${car.mileage} км"
            )

            Text(
                text = "Топливо: ${car.fuelType}"
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
            )

            // Кнопки редактирования и удаления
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
