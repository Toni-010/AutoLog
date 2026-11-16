
package com.example.autolog.ui.screens

import android.util.Log
import android.widget.Toast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.autolog.data.model.Car
import com.example.autolog.ui.viewmodel.CarViewModel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CarListScreen(
    viewModel: CarViewModel
) {

    // Получаем автомобили из Room
    val cars by viewModel.cars.collectAsStateWithLifecycle()

    // Контекст для уведомлений
    val context = LocalContext.current

    // Область выполнения корутин
    val scope = rememberCoroutineScope()

    // ID автомобиля, открытого пользователем
    var selectedCarId by remember {
        mutableStateOf<Long?>(null)
    }

    // Открыта ли история заправок
    var showRefuelings by remember {
        mutableStateOf(false)
    }

    // Открыта ли форма добавления
    var showAddForm by remember {
        mutableStateOf(false)
    }

    // Автомобиль для редактирования
    var editingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Автомобиль для удаления
    var deletingCar by remember {
        mutableStateOf<Car?>(null)
    }

    // Выполняется ли удаление
    var isDeleting by remember {
        mutableStateOf(false)
    }

    // Сообщение об ошибке удаления
    var deleteError by remember {
        mutableStateOf("")
    }

    // Находим автомобиль по его ID
    val selectedCar = cars.find {
        it.id == selectedCarId
    }

    // Системная кнопка "Назад" на экране автомобиля.
    // История заправок обрабатывает "Назад" самостоятельно.
    BackHandler(
        enabled = selectedCar != null &&
                !showRefuelings &&
                editingCar == null &&
                deletingCar == null
    ) {
        selectedCarId = null
    }

    // Выбираем, какой экран показать
    if (selectedCar != null && showRefuelings) {

        // История заправок конкретного автомобиля
        RefuelingHistoryRoute(
            car = selectedCar,

            onBack = {
                showRefuelings = false
            }
        )

    } else if (selectedCar != null) {

        // Подробная информация об автомобиле
        CarDetailScreen(
            car = selectedCar,

            onBack = {
                selectedCarId = null
                showRefuelings = false
            },

            onEdit = {
                editingCar = selectedCar
            },

            onDelete = {
                deleteError = ""
                deletingCar = selectedCar
            },

            onRefuelings = {
                showRefuelings = true
            }
        )

    } else {

        // Главный экран со списком автомобилей
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,

            floatingActionButton = {

                // По ТЗ не больше 10 автомобилей
                if (cars.size < 10) {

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
            }

        ) { paddingValues ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
            ) {

                // Заголовок
                Text(
                    text = "Мои автомобили",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    text = "Добавлено автомобилей: ${cars.size}/10",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(
                    modifier = Modifier.height(20.dp)
                )

                // Если автомобилей нет
                if (cars.isEmpty()) {

                    Card(
                        modifier = Modifier.fillMaxWidth(),

                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(12.dp)
                        ) {

                            Text(
                                text = "Автомобилей пока нет",
                                style =
                                    MaterialTheme.typography.titleLarge,
                                color =
                                    MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = "Нажмите кнопку +, " +
                                        "чтобы добавить первый автомобиль.",
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                } else {

                    // Список добавленных автомобилей
                    LazyColumn(
                        modifier = Modifier.weight(1f),

                        verticalArrangement =
                            Arrangement.spacedBy(12.dp),

                        contentPadding = PaddingValues(
                            bottom = 80.dp
                        )
                    ) {

                        items(
                            items = cars,
                            key = { car -> car.id }
                        ) { car ->

                            CarItem(
                                car = car,

                                onOpen = {
                                    selectedCarId = car.id
                                    showRefuelings = false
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

                // Сообщение о лимите автомобилей
                if (cars.size >= 10) {

                    Text(
                        text = "Достигнут лимит: 10 автомобилей",
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }

    // -------------------------------------------------
    // Форма добавления автомобиля
    // -------------------------------------------------

    if (showAddForm) {

        CarFormScreen(
            existingCars = cars,

            onSave = { car ->

                // Ждём сохранения в Room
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

    // -------------------------------------------------
    // Форма редактирования автомобиля
    // -------------------------------------------------

    editingCar?.let { car ->

        CarFormScreen(
            existingCars = cars,
            initialCar = car,

            onSave = { updatedCar ->

                // Ждём обновления в Room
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

    // -------------------------------------------------
    // Диалог подтверждения удаления
    // -------------------------------------------------

    deletingCar?.let { car ->

        AlertDialog(

            // Запрещаем закрывать окно во время удаления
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
                                "${car.brand} ${car.model}?"
                    )

                    Text(
                        text = "Это действие нельзя отменить.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )

                    // Показываем ошибку удаления
                    if (deleteError.isNotEmpty()) {

                        Text(
                            text = deleteError,
                            color = MaterialTheme.colorScheme.error,
                            style =
                                MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },

            // Кнопка подтверждения
            confirmButton = {

                Button(
                    enabled = !isDeleting,

                    onClick = {

                        if (!isDeleting) {

                            // Блокируем повторное нажатие
                            isDeleting = true
                            deleteError = ""

                            scope.launch {

                                try {

                                    // Ждём завершения удаления в Room
                                    viewModel.deleteCarAwait(car)

                                    // Если удалён открытый автомобиль,
                                    // возвращаемся к списку
                                    if (selectedCarId == car.id) {

                                        selectedCarId = null
                                        showRefuelings = false
                                    }

                                    // Закрываем диалог
                                    deletingCar = null

                                    // Уведомляем пользователя
                                    Toast.makeText(
                                        context,
                                        "Автомобиль успешно удалён",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    // Не подавляем отмену корутины
                                    throw e

                                } catch (e: Exception) {

                                    // Записываем ошибку в Logcat
                                    Log.e(
                                        "AutoLog",
                                        "Ошибка удаления автомобиля",
                                        e
                                    )

                                    // Оставляем окно открытым
                                    deleteError =
                                        "Не удалось удалить автомобиль. " +
                                                "Попробуйте ещё раз."

                                } finally {

                                    // Снимаем блокировку кнопок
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

            // Кнопка отмены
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

// -------------------------------------------------
// Карточка автомобиля в общем списке
// -------------------------------------------------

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

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Марка и модель
            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            // Государственный номер
            Text(
                text = car.licensePlate,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
            )

            // Основная информация
            Text(
                text = "Год выпуска: ${car.year}",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Пробег: ${car.mileage} км",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Тип топлива: ${car.fuelType}",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Кнопки управления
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
