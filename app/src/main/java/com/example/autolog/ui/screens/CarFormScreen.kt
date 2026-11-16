
package com.example.autolog.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.autolog.data.model.Car
import com.example.autolog.validation.CarValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CarFormScreen(
    existingCars: List<Car>,
    initialCar: Car? = null,
    onSave: suspend (Car) -> Unit,
    onDismiss: () -> Unit
) {

    // Определяем режим формы
    val isEditing = initialCar != null

    // Поля автомобиля
    var brand by remember(initialCar) {
        mutableStateOf(initialCar?.brand ?: "")
    }

    var model by remember(initialCar) {
        mutableStateOf(initialCar?.model ?: "")
    }

    var year by remember(initialCar) {
        mutableStateOf(initialCar?.year?.toString() ?: "")
    }

    var licensePlate by remember(initialCar) {
        mutableStateOf(initialCar?.licensePlate ?: "")
    }

    var mileage by remember(initialCar) {
        mutableStateOf(initialCar?.mileage?.toString() ?: "")
    }

    var fuelType by remember(initialCar) {
        mutableStateOf(initialCar?.fuelType ?: "АИ-95")
    }

    // Состояние формы
    var errorMessage by remember(initialCar) {
        mutableStateOf("")
    }

    var duplicateConfirmed by remember(initialCar) {
        mutableStateOf(false)
    }

    var fuelMenuExpanded by remember {
        mutableStateOf(false)
    }

    // Выполняется ли сохранение
    var isSaving by remember(initialCar) {
        mutableStateOf(false)
    }

    // Область для выполнения корутин
    val scope = rememberCoroutineScope()

    // Доступные виды топлива
    val fuelTypes = listOf(
        "АИ-92",
        "АИ-95",
        "ДТ",
        "Газ"
    )

    Dialog(
        onDismissRequest = {
            if (!isSaving) {
                onDismiss()
            }
        }
    ) {

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface
        ) {

            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // Заголовок формы
                Text(
                    text = if (isEditing)
                        "Редактировать автомобиль"
                    else
                        "Новый автомобиль",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Заполните информацию об автомобиле",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )

                // Марка автомобиля
                OutlinedTextField(
                    value = brand,
                    onValueChange = {
                        brand = it
                        duplicateConfirmed = false
                    },
                    label = {
                        Text("Марка")
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Модель автомобиля
                OutlinedTextField(
                    value = model,
                    onValueChange = {
                        model = it
                        duplicateConfirmed = false
                    },
                    label = {
                        Text("Модель")
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Год выпуска
                OutlinedTextField(
                    value = year,
                    onValueChange = {
                        year = it
                        duplicateConfirmed = false
                    },
                    label = {
                        Text("Год выпуска")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Государственный номер
                OutlinedTextField(
                    value = licensePlate,
                    onValueChange = {
                        licensePlate =
                            CarValidator.normalizePlate(it)

                        duplicateConfirmed = false
                    },
                    label = {
                        Text("Государственный номер")
                    },
                    placeholder = {
                        Text("А123ВС77")
                    },
                    supportingText = {
                        Text("Формат: А123ВС77 или А123ВС777")
                    },
                    isError = licensePlate.isNotEmpty() &&
                            !CarValidator.isValidRussianPlate(
                                licensePlate
                            ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Текущий пробег
                OutlinedTextField(
                    value = mileage,
                    onValueChange = {
                        mileage = it
                        duplicateConfirmed = false
                    },
                    label = {
                        Text("Пробег (км)")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Выбор типа топлива
                Box {

                    OutlinedButton(
                        onClick = {
                            fuelMenuExpanded = true
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Тип топлива: $fuelType")
                    }

                    DropdownMenu(
                        expanded = fuelMenuExpanded,
                        onDismissRequest = {
                            fuelMenuExpanded = false
                        }
                    ) {

                        fuelTypes.forEach { type ->

                            DropdownMenuItem(
                                text = {
                                    Text(type)
                                },
                                onClick = {
                                    fuelType = type
                                    fuelMenuExpanded = false
                                    duplicateConfirmed = false
                                }
                            )
                        }
                    }
                }

                // Сообщение об ошибке
                if (errorMessage.isNotEmpty()) {

                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Предупреждение о повторяющемся номере
                if (duplicateConfirmed) {

                    Text(
                        text = "Автомобиль с таким госномером " +
                                "уже существует. Нажмите " +
                                "«Сохранить всё равно», " +
                                "чтобы подтвердить добавление.",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Кнопки управления
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {

                    // Отмена
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving
                    ) {
                        Text("Отмена")
                    }

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    // Сохранение
                    Button(
                        enabled = !isSaving,

                        onClick = {

                            // Проверяем введённые данные
                            errorMessage = CarValidator.validate(
                                brand = brand,
                                model = model,
                                year = year,
                                licensePlate = licensePlate,
                                mileage = mileage
                            )

                            // Если ошибка — не сохраняем
                            if (errorMessage.isNotEmpty()) {
                                return@Button
                            }

                            // Нормализуем госномер
                            val normalizedPlate =
                                CarValidator.normalizePlate(
                                    licensePlate
                                )

                            // Проверяем дубликаты
                            val duplicate = existingCars.any { car ->

                                car.id != initialCar?.id &&
                                        CarValidator.normalizePlate(
                                            car.licensePlate
                                        ) == normalizedPlate
                            }

                            // Предупреждаем о совпадении номера
                            if (duplicate && !duplicateConfirmed) {
                                duplicateConfirmed = true
                                return@Button
                            }

                            // Создаём объект автомобиля
                            val car = Car(
                                id = initialCar?.id ?: 0,
                                brand = brand.trim(),
                                model = model.trim(),
                                year = year.toInt(),
                                licensePlate = normalizedPlate,
                                mileage = mileage.toInt(),
                                fuelType = fuelType
                            )

                            // Сохраняем автомобиль через ViewModel
                            scope.launch {

                                isSaving = true

                                try {

                                    // Ожидаем окончания сохранения
                                    onSave(car)

                                    // Закрываем форму только при успехе
                                    onDismiss()

                                } catch (e: CancellationException) {

                                    // Не перехватываем отмену корутины
                                    throw e

                                } catch (e: Exception) {

                                    // Записываем ошибку в Logcat
                                    Log.e(
                                        "AutoLog",
                                        "Ошибка сохранения автомобиля",
                                        e
                                    )

                                    // Сообщение пользователю
                                    errorMessage =
                                        "Не удалось сохранить автомобиль. " +
                                                "Попробуйте ещё раз."

                                } finally {

                                    isSaving = false
                                }
                            }
                        }
                    ) {

                        if (isSaving) {

                            // Показываем индикатор загрузки
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )

                        } else {

                            Text(
                                if (duplicateConfirmed)
                                    "Сохранить всё равно"
                                else
                                    "Сохранить"
                            )
                        }
                    }
                }
            }
        }
    }
}
