
package com.example.autolog.ui.screens

import android.util.Log

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Reminder
import com.example.autolog.data.repository.ReminderRepository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import java.time.LocalDate
import java.time.format.DateTimeParseException

@Composable
fun ReminderFormScreen(
    car: Car,
    initialReminder: Reminder? = null,
    onSave: suspend (Reminder) -> Unit,
    onDismiss: () -> Unit
) {

    val isEditing = initialReminder != null

    // Категории напоминаний
    val categories = ReminderRepository.CATEGORIES

    var category by remember(car.id, initialReminder?.id) {
        mutableStateOf(
            initialReminder?.category ?: categories.first()
        )
    }

    var message by remember(car.id, initialReminder?.id) {
        mutableStateOf(
            initialReminder?.message ?: ""
        )
    }

    // DATE или MILEAGE
    var conditionType by remember(
        car.id,
        initialReminder?.id
    ) {
        mutableStateOf(
            initialReminder?.conditionType
                ?: ReminderRepository.CONDITION_MILEAGE
        )
    }

    var targetDate by remember(car.id, initialReminder?.id) {
        mutableStateOf(
            initialReminder?.targetDate
                ?: LocalDate.now().plusDays(7).toString()
        )
    }

    var targetMileage by remember(
        car.id,
        initialReminder?.id
    ) {
        mutableStateOf(
            initialReminder?.targetMileage?.toString()
                ?: ""
        )
    }

    // Тип повторения
    var repeatType by remember(car.id, initialReminder?.id) {
        mutableStateOf(
            initialReminder?.repeatType
                ?: ReminderRepository.REPEAT_ONCE
        )
    }

    var repeatInterval by remember(
        car.id,
        initialReminder?.id
    ) {
        mutableStateOf(
            initialReminder?.repeatInterval?.toString()
                ?: ""
        )
    }

    var categoryExpanded by remember {
        mutableStateOf(false)
    }

    var isSaving by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    val scope = rememberCoroutineScope()

    // Правильный повтор для выбранного условия.
    val repeatingType = if (
        conditionType == ReminderRepository.CONDITION_DATE
    ) {
        ReminderRepository.REPEAT_MONTHS
    } else {
        ReminderRepository.REPEAT_KM
    }

    Dialog(
        onDismissRequest = {
            if (!isSaving) onDismiss()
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

                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Text(
                    text = if (isEditing) {
                        "Редактировать напоминание"
                    } else {
                        "Новое напоминание"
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

                // ---------------------------------
                // Категория
                // ---------------------------------

                Text(
                    text = "Тип напоминания",
                    style = MaterialTheme.typography.titleSmall
                )

                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    OutlinedButton(
                        onClick = {
                            categoryExpanded = true
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(category)
                    }

                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = {
                            categoryExpanded = false
                        }
                    ) {

                        categories.forEach { item ->

                            DropdownMenuItem(
                                text = { Text(item) },
                                onClick = {
                                    category = item
                                    categoryExpanded = false
                                    errorMessage = ""
                                }
                            )
                        }
                    }
                }

                // ---------------------------------
                // Текст уведомления
                // ---------------------------------

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        errorMessage = ""
                    },
                    label = {
                        Text("Текст уведомления")
                    },
                    placeholder = {
                        Text("Например: заменить масло и фильтр")
                    },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                // ---------------------------------
                // Условие: дата или пробег
                // ---------------------------------

                Text(
                    text = "Условие срабатывания",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    RadioButton(
                        selected = conditionType ==
                                ReminderRepository.CONDITION_MILEAGE,
                        onClick = {
                            conditionType =
                                ReminderRepository.CONDITION_MILEAGE

                            // Сброс несовместимого повторения
                            repeatType =
                                ReminderRepository.REPEAT_ONCE
                            repeatInterval = ""
                            errorMessage = ""
                        },
                        enabled = !isSaving
                    )

                    Text(
                        text = "По пробегу",
                        modifier = Modifier.padding(
                            top = 12.dp,
                            end = 12.dp
                        )
                    )

                    RadioButton(
                        selected = conditionType ==
                                ReminderRepository.CONDITION_DATE,
                        onClick = {
                            conditionType =
                                ReminderRepository.CONDITION_DATE

                            repeatType =
                                ReminderRepository.REPEAT_ONCE
                            repeatInterval = ""
                            errorMessage = ""
                        },
                        enabled = !isSaving
                    )

                    Text(
                        text = "По дате",
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                // ---------------------------------
                // Значение условия
                // ---------------------------------

                if (
                    conditionType ==
                    ReminderRepository.CONDITION_MILEAGE
                ) {

                    OutlinedTextField(
                        value = targetMileage,
                        onValueChange = {
                            targetMileage = it
                            errorMessage = ""
                        },
                        label = {
                            Text("Уведомить при пробеге (км)")
                        },
                        supportingText = {
                            Text(
                                "Текущий пробег: ${car.mileage} км"
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                } else {

                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = {
                            targetDate = it
                            errorMessage = ""
                        },
                        label = {
                            Text("Дата напоминания")
                        },
                        supportingText = {
                            Text("Формат: ГГГГ-ММ-ДД")
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                // ---------------------------------
                // Повторяемость
                // ---------------------------------

                Text(
                    text = "Повторение",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row {

                    RadioButton(
                        selected = repeatType ==
                                ReminderRepository.REPEAT_ONCE,
                        onClick = {
                            repeatType =
                                ReminderRepository.REPEAT_ONCE
                            repeatInterval = ""
                            errorMessage = ""
                        },
                        enabled = !isSaving
                    )

                    Text(
                        text = "Однократно",
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Row {

                    RadioButton(
                        selected = repeatType == repeatingType,
                        onClick = {
                            repeatType = repeatingType
                            errorMessage = ""
                        },
                        enabled = !isSaving
                    )

                    Text(
                        text = if (
                            conditionType ==
                            ReminderRepository.CONDITION_DATE
                        ) {
                            "Каждые N месяцев"
                        } else {
                            "Каждые N километров"
                        },
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                if (
                    repeatType != ReminderRepository.REPEAT_ONCE
                ) {

                    OutlinedTextField(
                        value = repeatInterval,
                        onValueChange = {
                            repeatInterval = it
                            errorMessage = ""
                        },
                        label = {
                            Text(
                                if (
                                    conditionType ==
                                    ReminderRepository.CONDITION_DATE
                                ) {
                                    "Интервал (месяцев)"
                                } else {
                                    "Интервал (км)"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMessage.isNotEmpty()) {

                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // ---------------------------------
                // Кнопки
                // ---------------------------------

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

                            val mileageValue =
                                targetMileage.trim().toIntOrNull()

                            val intervalValue =
                                repeatInterval.trim().toIntOrNull()

                            val parsedDate = if (
                                conditionType ==
                                ReminderRepository.CONDITION_DATE
                            ) {
                                try {
                                    LocalDate.parse(targetDate.trim())
                                } catch (
                                    e: DateTimeParseException
                                ) {
                                    null
                                }
                            } else {
                                null
                            }

                            // Проверки перед сохранением
                            errorMessage = when {

                                message.isBlank() ->
                                    "Введите текст уведомления"

                                conditionType ==
                                        ReminderRepository.CONDITION_DATE &&
                                        parsedDate == null ->
                                    "Укажите корректную дату"

                                conditionType ==
                                        ReminderRepository.CONDITION_MILEAGE &&
                                        (mileageValue == null ||
                                                mileageValue < 1) ->
                                    "Укажите пробег не менее 1 км"

                                repeatType !=
                                        ReminderRepository.REPEAT_ONCE &&
                                        (intervalValue == null ||
                                                intervalValue < 1) ->
                                    "Интервал повторения " +
                                            "должен быть больше 0"

                                else -> ""
                            }

                            if (errorMessage.isNotEmpty()) {
                                return@Button
                            }

                            // Создаём объект напоминания.
                            val reminder = Reminder(
                                id = initialReminder?.id ?: 0L,
                                carId = car.id,
                                category = category,
                                message = message.trim(),

                                conditionType = conditionType,

                                targetDate = if (
                                    conditionType ==
                                    ReminderRepository.CONDITION_DATE
                                ) {
                                    parsedDate?.toString()
                                } else {
                                    null
                                },

                                targetMileage = if (
                                    conditionType ==
                                    ReminderRepository.CONDITION_MILEAGE
                                ) {
                                    mileageValue
                                } else {
                                    null
                                },

                                repeatType = repeatType,

                                repeatInterval = if (
                                    repeatType ==
                                    ReminderRepository.REPEAT_ONCE
                                ) {
                                    null
                                } else {
                                    intervalValue
                                },

                                status =
                                    ReminderRepository.STATUS_ACTIVE,

                                notificationSent = false,

                                snoozedUntilDate = null
                            )

                            isSaving = true

                            scope.launch {

                                try {

                                    onSave(reminder)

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
                                        "Ошибка сохранения напоминания",
                                        e
                                    )

                                    errorMessage =
                                        "Не удалось сохранить напоминание"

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
