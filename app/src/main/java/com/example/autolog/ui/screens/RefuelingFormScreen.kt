
package com.example.autolog.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Refueling

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

@Composable
fun RefuelingFormScreen(
    car: Car,
    initialRefueling: Refueling? = null,
    onSave: suspend (Refueling) -> Unit,
    onDismiss: () -> Unit
) {

    val isEditing = initialRefueling != null

    // Дата заправки
    var date by remember(car.id, initialRefueling?.id) {
        mutableStateOf(
            initialRefueling?.date ?: LocalDate.now().toString()
        )
    }

    // Количество литров
    var liters by remember(car.id, initialRefueling?.id) {
        mutableStateOf(
            initialRefueling?.liters?.toString() ?: ""
        )
    }

    // Цена за литр
    var pricePerLiter by remember(car.id, initialRefueling?.id) {
        mutableStateOf(
            initialRefueling?.pricePerLiter?.toString() ?: ""
        )
    }

    // Пробег на момент заправки
    var mileage by remember(car.id, initialRefueling?.id) {
        mutableStateOf(
            initialRefueling?.mileage?.toString()
                ?: car.mileage.toString()
        )
    }

    // Тип топлива
    var fuelType by remember(car.id, initialRefueling?.id) {
        mutableStateOf(
            initialRefueling?.fuelType ?: car.fuelType
        )
    }

    // НОВОЕ: признак полной заправки
    var isFullTank by remember(car.id, initialRefueling?.id) {
        mutableStateOf(
            initialRefueling?.isFullTank ?: false
        )
    }

    var fuelMenuExpanded by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var isSaving by remember {
        mutableStateOf(false)
    }

    val scope = rememberCoroutineScope()

    val fuelTypes = listOf(
        "АИ-92",
        "АИ-95",
        "АИ-98",
        "АИ-100",
        "ДТ",
        "Газ"
    )

    // Разрешаем ввод через точку и запятую
    val litersNumber =
        liters.trim().replace(',', '.').toDoubleOrNull()

    val priceNumber =
        pricePerLiter.trim().replace(',', '.').toDoubleOrNull()

    // Автоматический расчёт стоимости
    val totalCost = if (
        litersNumber != null &&
        priceNumber != null &&
        litersNumber.isFinite() &&
        priceNumber.isFinite() &&
        litersNumber > 0 &&
        priceNumber > 0
    ) {
        litersNumber * priceNumber
    } else {
        0.0
    }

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

                // Заголовок
                Text(
                    text = if (isEditing)
                        "Редактировать заправку"
                    else
                        "Новая заправка",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "${car.brand} ${car.model}",
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = car.licensePlate,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                // Дата
                OutlinedTextField(
                    value = date,
                    onValueChange = {
                        date = it
                        errorMessage = ""
                    },
                    label = { Text("Дата заправки") },
                    supportingText = {
                        Text(
                            "ГГГГ-ММ-ДД. Будущие даты запрещены"
                        )
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Литры
                OutlinedTextField(
                    value = liters,
                    onValueChange = {
                        liters = it
                        errorMessage = ""
                    },
                    label = { Text("Количество топлива (л)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Цена за литр
                OutlinedTextField(
                    value = pricePerLiter,
                    onValueChange = {
                        pricePerLiter = it
                        errorMessage = ""
                    },
                    label = { Text("Цена за литр (₽)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Пробег
                OutlinedTextField(
                    value = mileage,
                    onValueChange = {
                        mileage = it
                        errorMessage = ""
                    },
                    label = { Text("Пробег при заправке (км)") },
                    supportingText = {
                        Text(
                            "Проверяется по соседним " +
                                    "заправкам в истории"
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                // Выбор топлива
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {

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
                                text = { Text(type) },
                                onClick = {
                                    fuelType = type
                                    fuelMenuExpanded = false
                                    errorMessage = ""
                                }
                            )
                        }
                    }
                }

                // НОВОЕ: выбор полной или частичной заправки
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor =
                            MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement =
                                Arrangement.spacedBy(4.dp)
                        ) {

                            Text(
                                text = "Заправка до полного бака",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = if (isFullTank)
                                    "Бак заполнен полностью"
                                else
                                    "Частичная заправка",
                                style = MaterialTheme.typography.bodySmall,
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = isFullTank,
                            onCheckedChange = {
                                isFullTank = it
                            },
                            enabled = !isSaving
                        )
                    }
                }

                // Общая стоимость
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor =
                            MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Text(
                            text = "Общая стоимость",
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = if (totalCost.isFinite()) {
                                String.format(
                                    Locale("ru", "RU"),
                                    "%,.2f ₽",
                                    totalCost
                                )
                            } else {
                                "Некорректная сумма"
                            },
                            style =
                                MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // Сообщение об ошибке
                if (errorMessage.isNotEmpty()) {

                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                // Кнопки управления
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

                    Spacer(Modifier.width(8.dp))

                    Button(
                        enabled = !isSaving,
                        onClick = {

                            val parsedDate = try {
                                LocalDate.parse(date.trim())
                            } catch (e: DateTimeParseException) {
                                null
                            }

                            val mileageNumber =
                                mileage.trim().toIntOrNull()

                            // Проверяем введённые значения
                            errorMessage = when {

                                parsedDate == null ->
                                    "Укажите корректную дату " +
                                            "в формате ГГГГ-ММ-ДД"

                                parsedDate.isAfter(LocalDate.now()) ->
                                    "Нельзя указать заправку в будущем"

                                litersNumber == null ||
                                        !litersNumber.isFinite() ||
                                        litersNumber <= 0 ->
                                    "Количество топлива должно " +
                                            "быть больше 0"

                                priceNumber == null ||
                                        !priceNumber.isFinite() ||
                                        priceNumber <= 0 ->
                                    "Цена за литр должна " +
                                            "быть больше 0"

                                !totalCost.isFinite() ->
                                    "Некорректная стоимость"

                                mileageNumber == null ||
                                        mileageNumber < 1 ->
                                    "Пробег должен быть " +
                                            "не менее 1 км"

                                fuelType.isBlank() ->
                                    "Выберите тип топлива"

                                else -> ""
                            }

                            if (errorMessage.isNotEmpty()) {
                                return@Button
                            }

                            val validDate =
                                parsedDate ?: return@Button

                            val validLiters =
                                litersNumber ?: return@Button

                            val validPrice =
                                priceNumber ?: return@Button

                            val validMileage =
                                mileageNumber ?: return@Button

                            // Создаём объект Refueling
                            val refueling = Refueling(
                                id = initialRefueling?.id ?: 0L,
                                carId = car.id,
                                date = validDate.toString(),
                                liters = validLiters,
                                pricePerLiter = validPrice,
                                mileage = validMileage,
                                fuelType = fuelType,

                                // Сохраняем выбор пользователя
                                isFullTank = isFullTank
                            )

                            isSaving = true

                            scope.launch {

                                try {

                                    // Проверки даты, уникальности,
                                    // пробега по соседям и
                                    // запись в Room
                                    onSave(refueling)

                                    // Закрываем после успеха
                                    onDismiss()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: IllegalArgumentException) {

                                    errorMessage =
                                        e.message ?: "Некорректные данные"

                                } catch (e: IllegalStateException) {

                                    errorMessage =
                                        e.message ?: "Ошибка сохранения"

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка сохранения заправки",
                                        e
                                    )

                                    errorMessage =
                                        "Не удалось сохранить заправку. " +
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
                                if (isEditing)
                                    "Сохранить"
                                else
                                    "Добавить"
                            )
                        }
                    }
                }
            }
        }
    }
}
