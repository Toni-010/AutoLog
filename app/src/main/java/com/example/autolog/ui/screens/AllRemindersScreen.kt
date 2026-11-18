
package com.example.autolog.ui.screens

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

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Reminder
import com.example.autolog.data.repository.ReminderRepository

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

@Composable
fun AllRemindersRoute(
    cars: List<Car>,
    onBack: () -> Unit,
    onOpenCar: (Long) -> Unit
) {

    val context = LocalContext.current

    // Используем существующую базу Room.
    val database = remember(context) {
        AutoLogDatabase.getDatabase(context)
    }

    val repository = remember(database) {
        ReminderRepository(
            database = database,
            reminderDao = database.reminderDao()
        )
    }

    // Подписываемся на напоминания всех автомобилей.
    val remindersFlow = remember(repository) {
        repository.getAllReminders()
    }

    val reminders by remindersFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    AllRemindersScreen(
        cars = cars,
        reminders = reminders,
        onBack = onBack,
        onOpenCar = onOpenCar
    )
}

@Composable
fun AllRemindersScreen(
    cars: List<Car>,
    reminders: List<Reminder>,
    onBack: () -> Unit,
    onOpenCar: (Long) -> Unit
) {

    // Быстрый поиск автомобиля по ID.
    val carsById = remember(cars) {
        cars.associateBy { it.id }
    }

    // Фильтр списка:
    // false - все записи;
    // true - только незавершённые.
    var showOnlyActive by remember {
        mutableStateOf(false)
    }

    val visibleReminders = if (showOnlyActive) {
        reminders.filter {
            it.status != ReminderRepository.STATUS_COMPLETED
        }
    } else {
        reminders
    }

    val activeCount = reminders.count {
        it.status == ReminderRepository.STATUS_ACTIVE
    }

    val dueCount = reminders.count {
        it.status == ReminderRepository.STATUS_DUE
    }

    val completedCount = reminders.count {
        it.status == ReminderRepository.STATUS_COMPLETED
    }

    BackHandler {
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

                TextButton(onClick = onBack) {
                    Text("← Назад к автомобилям")
                }

                Text(
                    text = "Все напоминания",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Напоминания по всем автомобилям",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                bottom = 32.dp
            )
        ) {

            // ------------------------------------
            // Статистика напоминаний
            // ------------------------------------

            item {

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        ReminderSummaryTile(
                            title = "Всего",
                            value = reminders.size,
                            modifier = Modifier.weight(1f)
                        )

                        ReminderSummaryTile(
                            title = "Ожидают",
                            value = activeCount,
                            modifier = Modifier.weight(1f)
                        )

                        ReminderSummaryTile(
                            title = "К выполнению",
                            value = dueCount,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (completedCount > 0) {

                        Text(
                            text = "Выполнено: $completedCount",
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // ------------------------------------
            // Фильтр
            // ------------------------------------

            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    FilterChip(
                        selected = !showOnlyActive,
                        onClick = {
                            showOnlyActive = false
                        },
                        label = {
                            Text("Все")
                        }
                    )

                    FilterChip(
                        selected = showOnlyActive,
                        onClick = {
                            showOnlyActive = true
                        },
                        label = {
                            Text("Незавершённые")
                        }
                    )
                }
            }

            // ------------------------------------
            // Пустой список
            // ------------------------------------

            if (visibleReminders.isEmpty()) {

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth(),

                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.surface
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(12.dp)
                        ) {

                            Text(
                                text = "🔔",
                                style =
                                    MaterialTheme.typography.displayMedium
                            )

                            Text(
                                text = if (reminders.isEmpty()) {
                                    "Напоминаний пока нет"
                                } else {
                                    "Нет незавершённых напоминаний"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )

                            Text(
                                text = if (reminders.isEmpty()) {
                                    "Откройте автомобиль и создайте " +
                                            "первое напоминание."
                                } else {
                                    "Все напоминания выполнены."
                                },
                                color =
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                            )
                        }
                    }
                }

            } else {

                // ------------------------------------
                // Общий список
                // ------------------------------------

                items(
                    items = visibleReminders,
                    key = { reminder -> reminder.id }
                ) { reminder ->

                    val car = carsById[reminder.carId]

                    AllReminderCard(
                        reminder = reminder,
                        car = car,

                        onOpen = {
                            onOpenCar(reminder.carId)
                        }
                    )
                }
            }
        }
    }
}

// ------------------------------------
// Статистика
// ------------------------------------

@Composable
private fun ReminderSummaryTile(
    title: String,
    value: Int,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),

            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )

            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ------------------------------------
// Карточка напоминания
// ------------------------------------

@Composable
private fun AllReminderCard(
    reminder: Reminder,
    car: Car?,
    onOpen: () -> Unit
) {

    val isCompleted =
        reminder.status == ReminderRepository.STATUS_COMPLETED

    val isDue =
        reminder.status == ReminderRepository.STATUS_DUE

    val isSnoozed =
        reminder.snoozedUntilDate != null &&
                !isCompleted

    val statusText = when {

        isCompleted -> "Выполнено"

        isSnoozed ->
            "Отложено до ${formatReminderDate(reminder.snoozedUntilDate)}"

        isDue -> "Требует выполнения"

        else -> "Ожидает"
    }

    val conditionText = if (
        reminder.conditionType ==
        ReminderRepository.CONDITION_DATE
    ) {

        "📅 ${formatReminderDate(reminder.targetDate)}"

    } else {

        val mileage = reminder.targetMileage ?: 0

        "🚗 ${String.format(Locale("ru", "RU"), "%,d", mileage)} км"
    }

    val repeatText = when (reminder.repeatType) {

        ReminderRepository.REPEAT_KM ->
            "Каждые ${reminder.repeatInterval} км"

        ReminderRepository.REPEAT_MONTHS ->
            "Каждые ${reminder.repeatInterval} месяцев"

        else -> "Однократно"
    }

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
                text = "🔔 ${reminder.category}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            // Автомобиль, которому принадлежит запись.
            Text(
                text = if (car != null) {
                    "${car.brand} ${car.model} · ${car.licensePlate}"
                } else {
                    "Автомобиль не найден"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = reminder.message,
                color = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider()

            Text(
                text = conditionText,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = repeatText,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
            ) {

                Text(
                    text = statusText,

                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 6.dp
                    ),

                    color = if (isDue && !isSnoozed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
            }

            Button(
                onClick = onOpen,
                enabled = car != null,
                modifier = Modifier.fillMaxWidth()
            ) {

                Text("Открыть напоминания автомобиля")
            }
        }
    }
}

// ------------------------------------
// Форматирование даты
// ------------------------------------

private fun formatReminderDate(
    date: String?
): String {

    if (date.isNullOrBlank()) {
        return "Не указана"
    }

    return try {

        val input = LocalDate.parse(date)

        val formatter = DateTimeFormatter.ofPattern(
            "dd.MM.yyyy",
            Locale("ru", "RU")
        )

        input.format(formatter)

    } catch (e: DateTimeParseException) {

        date
    }
}
