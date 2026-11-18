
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Reminder
import com.example.autolog.data.repository.ReminderRepository
import com.example.autolog.ui.viewmodel.ReminderViewModel
import com.example.autolog.ui.viewmodel.ReminderViewModelFactory

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import com.example.autolog.notifications.ReminderScheduler

@Composable
fun ReminderListScreen(
    car: Car,
    viewModel: ReminderViewModel,
    onBack: () -> Unit
) {

    val reminders by viewModel.reminders
        .collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // ID напоминания, над которым сейчас
    // выполняется операция.
    var processingReminderId by remember {
        mutableStateOf<Long?>(null)
    }

    var showAddForm by remember(car.id) {
        mutableStateOf(false)
    }

    var editingReminder by remember(car.id) {
        mutableStateOf<Reminder?>(null)
    }

    var deletingReminder by remember(car.id) {
        mutableStateOf<Reminder?>(null)
    }

    var isDeleting by remember {
        mutableStateOf(false)
    }

    var deleteError by remember {
        mutableStateOf("")
    }

    // Не перехватываем системную кнопку "Назад",
    // если открыт один из диалогов.
    BackHandler(
        enabled = !showAddForm &&
                editingReminder == null &&
                deletingReminder == null
    ) {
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

                TextButton(
                    onClick = onBack,
                    enabled = !showAddForm &&
                            editingReminder == null &&
                            deletingReminder == null
                ) {
                    Text("← Назад к автомобилю")
                }

                Text(
                    text = "Напоминания",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "${car.brand} ${car.model}",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = car.licensePlate,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },

        floatingActionButton = {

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

    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),

            verticalArrangement = Arrangement.spacedBy(12.dp),

            contentPadding = PaddingValues(bottom = 96.dp)
        ) {

            item {

                Card(
                    modifier = Modifier.fillMaxWidth(),

                    colors = CardDefaults.cardColors(
                        containerColor =
                            MaterialTheme.colorScheme.surface
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Text(
                            text = "Всего напоминаний",
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = reminders.size.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )

                        Text(
                            text = "Активных: " +
                                    reminders.count {
                                        it.status !=
                                                ReminderRepository.STATUS_COMPLETED
                                    },
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (reminders.isEmpty()) {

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
                                text = "🔔 Напоминаний пока нет",
                                style = MaterialTheme.typography.titleLarge
                            )

                            Text(
                                text = "Нажмите +, чтобы добавить " +
                                        "первое напоминание.",
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

            } else {

                items(
                    items = reminders,
                    key = { it.id }
                ) { reminder ->


                    ReminderCard(
                        reminder = reminder,

                        // Не разрешаем повторное нажатие,
                        // пока операция выполняется.
                        isProcessing = processingReminderId != null,

                        onEdit = {
                            editingReminder = reminder
                        },

                        onDelete = {
                            deleteError = ""
                            deletingReminder = reminder
                        },

                        // НОВОЕ: отметка о выполнении
                        onComplete = {

                            processingReminderId = reminder.id

                            scope.launch {

                                try {

                                    viewModel.completeReminder(reminder)

                                    Toast.makeText(
                                        context,
                                        "Напоминание выполнено",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка завершения напоминания",
                                        e
                                    )

                                    Toast.makeText(
                                        context,
                                        e.message ?: "Не удалось выполнить",
                                        Toast.LENGTH_LONG
                                    ).show()

                                } finally {

                                    processingReminderId = null
                                }
                            }
                        },

                        // НОВОЕ: откладывание на 7 дней
                        onSnooze = {

                            processingReminderId = reminder.id

                            scope.launch {

                                try {

                                    viewModel.snoozeReminder(reminder)

                                    Toast.makeText(
                                        context,
                                        "Напоминание отложено на 7 дней",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка откладывания напоминания",
                                        e
                                    )

                                    Toast.makeText(
                                        context,
                                        e.message ?: "Не удалось отложить",
                                        Toast.LENGTH_LONG
                                    ).show()

                                } finally {

                                    processingReminderId = null
                                }
                            }
                        }
                    )

                }
            }
        }
    }

    // -----------------------------------
    // Добавление напоминания
    // -----------------------------------

    if (showAddForm) {

        ReminderFormScreen(
            car = car,

            onSave = { reminder ->

                viewModel.saveReminder(reminder)

                ReminderScheduler.checkNow(context)

                Toast.makeText(
                    context,
                    "Напоминание добавлено",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                showAddForm = false
            }
        )
    }

    // -----------------------------------
    // Редактирование напоминания
    // -----------------------------------

    editingReminder?.let { reminder ->

        ReminderFormScreen(
            car = car,
            initialReminder = reminder,

            onSave = { updated ->

                viewModel.saveReminder(updated)

                ReminderScheduler.checkNow(context)

                Toast.makeText(
                    context,
                    "Напоминание обновлено",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onDismiss = {
                editingReminder = null
            }
        )
    }

    // -----------------------------------
    // Удаление напоминания
    // -----------------------------------

    deletingReminder?.let { reminder ->

        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    deletingReminder = null
                    deleteError = ""
                }
            },

            title = {
                Text("Удаление напоминания")
            },

            text = {

                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = "Удалить напоминание «" +
                                reminder.category + "»?"
                    )

                    Text(
                        text = "Это действие нельзя отменить.",
                        color = MaterialTheme.colorScheme.error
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
                            MaterialTheme.colorScheme.error
                    ),

                    onClick = {

                        if (!isDeleting) {

                            isDeleting = true
                            deleteError = ""

                            scope.launch {

                                try {

                                    viewModel.deleteReminder(reminder)

                                    deletingReminder = null

                                    Toast.makeText(
                                        context,
                                        "Напоминание удалено",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } catch (e: CancellationException) {

                                    throw e

                                } catch (e: Exception) {

                                    Log.e(
                                        "AutoLog",
                                        "Ошибка удаления напоминания",
                                        e
                                    )

                                    deleteError =
                                        "Не удалось удалить напоминание"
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
                            color = MaterialTheme.colorScheme.onError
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
                        deletingReminder = null
                        deleteError = ""
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

// -----------------------------------
// Карточка одного напоминания
// -----------------------------------


@Composable
private fun ReminderCard(
    reminder: Reminder,
    isProcessing: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit
) {

    val isCompleted =
        reminder.status == ReminderRepository.STATUS_COMPLETED

    val isDue =
        reminder.status == ReminderRepository.STATUS_DUE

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

            // ----------------------------------
            // Заголовок
            // ----------------------------------

            Text(
                text = "🔔 ${reminder.category}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = reminder.message,
                color = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider()

            // ----------------------------------
            // Условие срабатывания
            // ----------------------------------

            val conditionText = if (
                reminder.conditionType ==
                ReminderRepository.CONDITION_DATE
            ) {

                "📅 Дата: ${reminder.targetDate}"

            } else {

                "🚗 Пробег: ${reminder.targetMileage} км"
            }

            Text(
                text = conditionText,
                color = MaterialTheme.colorScheme.onSurface
            )

            // ----------------------------------
            // Повторяемость
            // ----------------------------------

            val repeatText = when (reminder.repeatType) {

                ReminderRepository.REPEAT_KM -> {
                    "Каждые ${reminder.repeatInterval} км"
                }

                ReminderRepository.REPEAT_MONTHS -> {
                    "Каждые ${reminder.repeatInterval} месяцев"
                }

                else -> {
                    "Однократно"
                }
            }

            Text(
                text = "Повторение: $repeatText",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ----------------------------------
            // Статус
            // ----------------------------------

            val isSnoozed =
                reminder.snoozedUntilDate != null &&
                        !isCompleted

            val statusText = when {

                isCompleted -> {
                    "Выполнено"
                }

                isSnoozed -> {
                    "Отложено до ${reminder.snoozedUntilDate}"
                }

                isDue -> {
                    "Требует выполнения"
                }

                else -> {
                    "Ожидает"
                }
            }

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

                    color = if (isDue) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
            }

            // ----------------------------------
            // Выполнено / Отложить
            // ----------------------------------

            if (!isCompleted) {

                // Кнопка выполнения доступна
                // даже до наступления срока.
                Button(
                    onClick = onComplete,
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text("✓ Выполнено")
                }

                // Откладывать можно только
                // напоминание, срок которого наступил.
                if (isDue) {

                    OutlinedButton(
                        onClick = onSnooze,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Text("Отложить на 7 дней")
                    }
                }
            }

            HorizontalDivider()

            // ----------------------------------
            // Изменить / Удалить
            // ----------------------------------

            Row(
                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {

                OutlinedButton(
                    onClick = onEdit,
                    enabled = !isProcessing,
                    modifier = Modifier.weight(1f)
                ) {

                    Text("Изменить")
                }

                OutlinedButton(
                    onClick = onDelete,
                    enabled = !isProcessing,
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


// -----------------------------------
// Подключение экрана к Room
// -----------------------------------

@Composable
fun ReminderListRoute(
    car: Car,
    onBack: () -> Unit
) {

    val context = LocalContext.current

    val database = remember(context) {
        AutoLogDatabase.getDatabase(context)
    }

    val repository = remember(database) {
        ReminderRepository(
            database = database,
            reminderDao = database.reminderDao()
        )
    }

    val factory = remember(repository, car.id) {
        ReminderViewModelFactory(
            repository = repository,
            carId = car.id
        )
    }

    val reminderViewModel: ReminderViewModel = viewModel(
        key = "reminders_${car.id}",
        factory = factory
    )

    ReminderListScreen(
        car = car,
        viewModel = reminderViewModel,
        onBack = onBack
    )
}
