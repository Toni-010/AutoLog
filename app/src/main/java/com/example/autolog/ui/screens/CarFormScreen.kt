
package com.example.autolog.ui.screens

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

@Composable
fun CarFormScreen(
    existingCars: List<Car>,
    onSave: (Car) -> Unit,
    onDismiss: () -> Unit
) {

    // Значения полей формы
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var licensePlate by remember { mutableStateOf("") }
    var mileage by remember { mutableStateOf("") }
    var fuelType by remember { mutableStateOf("АИ-95") }

    // Ошибки и предупреждения
    var errorMessage by remember { mutableStateOf("") }
    var duplicateConfirmed by remember { mutableStateOf(false) }

    // Состояние меню выбора топлива
    var fuelMenuExpanded by remember { mutableStateOf(false) }

    val fuelTypes = listOf(
        "АИ-92", "АИ-95", "ДТ", "Газ"
    )

    Dialog(onDismissRequest = onDismiss) {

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

                Text(
                    text = "Новый автомобиль",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Заполните данные автомобиля",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Марка
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Марка") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Модель
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Модель") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Год выпуска
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Год выпуска") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Государственный номер
                OutlinedTextField(
                    value = licensePlate,
                    onValueChange = {
                        licensePlate = it
                        duplicateConfirmed = false
                    },
                    label = { Text("Государственный номер") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Пробег
                OutlinedTextField(
                    value = mileage,
                    onValueChange = { mileage = it },
                    label = { Text("Пробег (км)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Выбор типа топлива
                Box {
                    OutlinedButton(
                        onClick = { fuelMenuExpanded = true },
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
                                text = { Text(type) },
                                onClick = {
                                    fuelType = type
                                    fuelMenuExpanded = false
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

                // Предупреждение о дубликате
                if (duplicateConfirmed) {
                    Text(
                        text = "Автомобиль с таким госномером " +
                                "уже существует. " +
                                "Нажмите «Сохранить всё равно», " +
                                "чтобы добавить его.",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Кнопки формы
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {

                    TextButton(onClick = onDismiss) {
                        Text("Отмена")
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {

                            val yearNumber = year.toIntOrNull()
                            val mileageNumber = mileage.toIntOrNull()

                            // Проверяем данные
                            errorMessage = when {
                                brand.isBlank() ->
                                    "Введите марку автомобиля"

                                brand.trim().length > 50 ->
                                    "Марка: максимум 50 символов"

                                model.isBlank() ->
                                    "Введите модель автомобиля"

                                model.trim().length > 50 ->
                                    "Модель: максимум 50 символов"

                                yearNumber == null ||
                                        yearNumber !in 1900..2100 ->
                                    "Год должен быть от 1900 до 2100"

                                licensePlate.isBlank() ->
                                    "Введите государственный номер"

                                licensePlate.trim().length > 20 ->
                                    "Госномер: максимум 20 символов"

                                mileageNumber == null ||
                                        mileageNumber < 0 ->
                                    "Пробег должен быть целым числом от 0"

                                else -> ""
                            }

                            // Если есть ошибка, не сохраняем
                            if (errorMessage.isNotEmpty()) {
                                return@Button
                            }

                            // Проверяем совпадение госномера
                            val duplicate = existingCars.any { car ->
                                car.licensePlate.trim().equals(
                                    licensePlate.trim(),
                                    ignoreCase = true
                                )
                            }

                            if (duplicate && !duplicateConfirmed) {
                                duplicateConfirmed = true
                                return@Button
                            }

                            // Создаём объект автомобиля
                            val newCar = Car(
                                brand = brand.trim(),
                                model = model.trim(),
                                year = yearNumber!!,
                                licensePlate = licensePlate.trim(),
                                mileage = mileageNumber!!,
                                fuelType = fuelType
                            )

                            // Передаём автомобиль для сохранения
                            onSave(newCar)
                        }
                    ) {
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
