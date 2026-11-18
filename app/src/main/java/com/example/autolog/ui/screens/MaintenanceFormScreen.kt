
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
import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.repository.MaintenanceRepository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import java.time.LocalDate
import java.time.format.DateTimeParseException

@Composable
fun MaintenanceFormScreen(
    car: Car,
    initialMaintenance: Maintenance? = null,
    onSave: suspend (Maintenance) -> Unit,
    onDismiss: () -> Unit
) {

    val isEditing = initialMaintenance != null

    val categories = MaintenanceRepository.CATEGORIES

    // Дата выполнения работ.
    var date by remember(car.id, initialMaintenance?.id) {
        mutableStateOf(
            initialMaintenance?.date
                ?: LocalDate.now().toString()
        )
    }

    // Категория обслуживания.
    var category by remember(car.id, initialMaintenance?.id) {
        mutableStateOf(
            initialMaintenance?.category
                ?: categories.first()
        )
    }

    // Пробег на момент работ.
    var mileage by remember(car.id, initialMaintenance?.id) {
        mutableStateOf(
            initialMaintenance?.mileage?.toString()
                ?: car.mileage.toString()
        )
    }

    // Стоимость обслуживания.
    var cost by remember(car.id, initialMaintenance?.id) {
        mutableStateOf(
            initialMaintenance?.cost?.toString() ?: ""
        )
    }

    // Название сервиса.
    var serviceName by remember(car.id, initialMaintenance?.id) {
        mutableStateOf(
            initialMaintenance?.serviceName ?: ""
        )
    }

    // Необязательный комментарий.
    var comment by remember(car.id, initialMaintenance?.id) {
        mutableStateOf(
            initialMaintenance?.comment ?: ""
        )
    }

    var categoryMenuExpanded by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var isSaving by remember {
        mutableStateOf(false)
    }

    val scope = rememberCoroutineScope()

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

                Text(
                    text = if (isEditing) {
                        "Редактировать обслуживание"
                    } else {
                        "Новое обслуживание"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "${car.brand} ${car.model}",
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = car.licensePlate,
                    color =
                        MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                // Дата работ.
                OutlinedTextField(
                    value = date,
                    onValueChange = {
                        date = it
                        errorMessage = ""
                    },
                    label = {
                        Text("Дата работ")
                    },
                    supportingText = {
                        Text("Формат: ГГГГ-ММ-ДД")
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Тип обслуживания.
                Text(
                    text = "Тип работ",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    OutlinedButton(
                        onClick = {
                            categoryMenuExpanded = true
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(category)
                    }

                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = {
                            categoryMenuExpanded = false
                        }
                    ) {

                        categories.forEach { type ->

                            DropdownMenuItem(
                                text = {
                                    Text(type)
                                },
                                onClick = {
                                    category = type
                                    categoryMenuExpanded = false
                                    errorMessage = ""
                                }
                            )
                        }
                    }
                }

                // Пробег.
                OutlinedTextField(
                    value = mileage,
                    onValueChange = {
                        mileage = it
                        errorMessage = ""
                    },
                    label = {
                        Text("Пробег на момент работ (км)")
                    },
                    supportingText = {
                        Text(
                            "Можно указывать пробег " +
                                    "из прошлой истории"
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Стоимость.
                OutlinedTextField(
                    value = cost,
                    onValueChange = {
                        cost = it
                        errorMessage = ""
                    },
                    label = {
                        Text("Стоимость работ (₽)")
                    },
                    supportingText = {
                        Text("Для бесплатных работ укажите 0")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // СТО или сервис.
                OutlinedTextField(
                    value = serviceName,
                    onValueChange = {
                        serviceName = it
                        errorMessage = ""
                    },
                    label = {
                        Text("СТО / сервис")
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Комментарий.
                OutlinedTextField(
                    value = comment,
                    onValueChange = {
                        comment = it
                    },
                    label = {
                        Text("Комментарий (необязательно)")
                    },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage.isNotEmpty()) {

                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                // Кнопки.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {

                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving
                    ) {
                        Text("Отмена")
                    }

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    Button(
                        enabled = !isSaving,
                        onClick = {

                            val parsedDate = try {
                                LocalDate.parse(date.trim())
                            } catch (e: DateTimeParseException) {
                                null
                            }

                            val parsedMileage =
                                mileage.trim().toIntOrNull()

                            val parsedCost = cost
                                .trim()
                                .replace(',', '.')
                                .toDoubleOrNull()

                            errorMessage = when {

                                parsedDate == null ->
                                    "Укажите корректную дату " +
                                            "в формате ГГГГ-ММ-ДД"

                                parsedDate.isAfter(LocalDate.now()) ->
                                    "Дата работ не может быть в будущем"

                                category !in categories ->
                                    "Выберите тип работ"

                                parsedMileage == null ||
                                        parsedMileage < 1 ->
                                    "Пробег должен быть не менее 1 км"

                                parsedCost == null ||
                                        !parsedCost.isFinite() ||
                                        parsedCost < 0.0 ->
                                    "Стоимость должна быть " +
                                            "неотрицательным числом"

                                serviceName.isBlank() ->
                                    "Укажите название СТО или сервиса"

                                else -> ""
                            }

                            if (errorMessage.isNotEmpty()) {
                                return@Button
                            }

                            val validDate =
                                parsedDate ?: return@Button

                            val validMileage =
                                parsedMileage ?: return@Button

                            val validCost =
                                parsedCost ?: return@Button

                            val maintenance = Maintenance(
                                id = initialMaintenance?.id ?: 0L,
                                carId = car.id,
                                date = validDate.toString(),
                                category = category,
                                mileage = validMileage,
                                cost = validCost,
                                serviceName = serviceName.trim(),
                                comment = comment.trim()
                            )

                            isSaving = true

                            scope.launch {

                                try {

                                    // Repository проверяет лимит
                                    // и сохраняет запись в Room.
                                    onSave(maintenance)

                                    // Закрываем только после успеха.
                                    onDismiss()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: IllegalArgumentException) {

                                    errorMessage = e.message
                                        ?: "Некорректные данные"

                                } catch (e: IllegalStateException) {

                                    errorMessage = e.message
                                        ?: "Ошибка сохранения"

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка сохранения ТО",
                                        e
                                    )

                                    errorMessage =
                                        "Не удалось сохранить запись. " +
                                                "Попробуйте ещё раз."

                                } finally {

                                    isSaving = false
                                }
                            }
                        }
                    ) {

                        if (isSaving) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color =
                                    MaterialTheme.colorScheme.onPrimary
                            )

                        } else {

                            Text(
                                if (isEditing) {
                                    "Сохранить"
                                } else {
                                    "Добавить"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
