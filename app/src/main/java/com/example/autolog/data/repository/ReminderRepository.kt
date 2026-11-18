
package com.example.autolog.data.repository

import androidx.room.withTransaction

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.local.ReminderDao
import com.example.autolog.data.model.Reminder

import kotlinx.coroutines.flow.Flow

import java.time.LocalDate
import java.time.format.DateTimeParseException

class ReminderRepository(
    private val database: AutoLogDatabase,
    private val reminderDao: ReminderDao
) {

    companion object {

        // Ограничение из технического задания
        const val MAX_ACTIVE_REMINDERS = 50

        // Типы напоминаний
        val CATEGORIES = listOf(
            "Замена масла",
            "Страховка",
            "Техосмотр",
            "Замена фильтров",
            "Другое"
        )

        // Условия срабатывания
        const val CONDITION_DATE = "DATE"
        const val CONDITION_MILEAGE = "MILEAGE"

        // Повторяемость
        const val REPEAT_ONCE = "ONCE"
        const val REPEAT_KM = "EVERY_KM"
        const val REPEAT_MONTHS = "EVERY_MONTHS"

        // Статусы
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_DUE = "DUE"
        const val STATUS_COMPLETED = "COMPLETED"
    }

    // Напоминания выбранного автомобиля
    fun getRemindersByCar(
        carId: Long
    ): Flow<List<Reminder>> {

        return reminderDao.getRemindersByCar(carId)
    }

    // Напоминания всех автомобилей
    fun getAllReminders(): Flow<List<Reminder>> {

        return reminderDao.getAllReminders()
    }

    // Получение одного напоминания
    suspend fun getReminderById(
        id: Long
    ): Reminder? {

        return reminderDao.getReminderById(id)
    }

    // Список для будущей автоматической проверки
    suspend fun getPendingReminders(): List<Reminder> {

        return reminderDao.getPendingReminders()
    }

    // -----------------------------------------
    // Добавление и редактирование напоминания
    // -----------------------------------------

    suspend fun saveReminder(
        reminder: Reminder
    ) {

        require(reminder.carId > 0) {
            "Выберите автомобиль"
        }

        require(reminder.category in CATEGORIES) {
            "Выберите тип напоминания"
        }

        require(reminder.message.isNotBlank()) {
            "Введите текст напоминания"
        }

        require(
            reminder.conditionType == CONDITION_DATE ||
                    reminder.conditionType == CONDITION_MILEAGE
        ) {
            "Выберите условие срабатывания"
        }

        // Проверяем основное условие
        when (reminder.conditionType) {

            CONDITION_DATE -> {

                require(reminder.targetMileage == null) {
                    "Для напоминания по дате " +
                            "пробег указывать не нужно"
                }

                val dateText = reminder.targetDate

                require(!dateText.isNullOrBlank()) {
                    "Укажите дату напоминания"
                }

                val targetDate = try {

                    LocalDate.parse(dateText)

                } catch (e: DateTimeParseException) {

                    throw IllegalArgumentException(
                        "Некорректная дата напоминания"
                    )
                }

                require(
                    targetDate.toString() == dateText
                ) {
                    "Используйте формат ГГГГ-ММ-ДД"
                }
            }

            CONDITION_MILEAGE -> {

                require(reminder.targetDate == null) {
                    "Для напоминания по пробегу " +
                            "дату указывать не нужно"
                }

                require(
                    reminder.targetMileage != null &&
                            reminder.targetMileage >= 1
                ) {
                    "Пробег срабатывания " +
                            "должен быть не менее 1 км"
                }
            }
        }

        // Проверяем повторяемость
        when (reminder.repeatType) {

            REPEAT_ONCE -> {

                require(reminder.repeatInterval == null) {
                    "Для однократного напоминания " +
                            "интервал не требуется"
                }
            }

            REPEAT_KM -> {

                require(
                    reminder.conditionType == CONDITION_MILEAGE
                ) {
                    "Повторение по километрам доступно " +
                            "только для напоминаний по пробегу"
                }

                require(
                    reminder.repeatInterval != null &&
                            reminder.repeatInterval > 0
                ) {
                    "Укажите интервал повторения в км"
                }
            }

            REPEAT_MONTHS -> {

                require(
                    reminder.conditionType == CONDITION_DATE
                ) {
                    "Повторение по месяцам доступно " +
                            "только для напоминаний по дате"
                }

                require(
                    reminder.repeatInterval != null &&
                            reminder.repeatInterval > 0
                ) {
                    "Укажите интервал повторения " +
                            "в месяцах"
                }
            }

            else -> {

                throw IllegalArgumentException(
                    "Некорректный тип повторения"
                )
            }
        }

        // Сохраняем запись и проверяем лимит
        // внутри одной транзакции Room.
        database.withTransaction {

            check(
                reminderDao.carExists(reminder.carId)
            ) {
                "Автомобиль не найден"
            }

            if (reminder.id == 0L) {

                // Новое напоминание
                checkReminderLimit()

                reminderDao.insertReminder(
                    reminder.copy(
                        message = reminder.message.trim(),
                        status = STATUS_ACTIVE,
                        notificationSent = false,
                        snoozedUntilDate = null
                    )
                )

            } else {

                // Редактирование
                val existing = reminderDao
                    .getReminderById(reminder.id)

                check(existing != null) {
                    "Напоминание не найдено"
                }

                // Если редактируем уже завершённое
                // напоминание, оно снова станет активным.
                // Значит, потребуется свободное место.
                if (existing.status == STATUS_COMPLETED) {

                    checkReminderLimit()
                }

                // При изменении параметров запускаем
                // новый цикл с новыми условиями.
                val updatedRows = reminderDao.updateReminder(
                    reminder.copy(
                        message = reminder.message.trim(),
                        status = STATUS_ACTIVE,
                        notificationSent = false,
                        snoozedUntilDate = null
                    )
                )

                check(updatedRows == 1) {
                    "Не удалось обновить напоминание"
                }
            }
        }
    }

    // -----------------------------------------
    // Удаление напоминания
    // -----------------------------------------

    suspend fun deleteReminder(
        reminder: Reminder
    ) {

        database.withTransaction {

            val existing = reminderDao
                .getReminderById(reminder.id)

            check(existing != null) {
                "Напоминание уже удалено"
            }

            val deletedRows = reminderDao
                .deleteReminder(existing)

            check(deletedRows == 1) {
                "Не удалось удалить напоминание"
            }
        }
    }

    // -----------------------------------------
    // Проверка общего лимита
    // -----------------------------------------

    private suspend fun checkReminderLimit() {

        val activeCount = reminderDao
            .getActiveReminderCount()

        check(activeCount < MAX_ACTIVE_REMINDERS) {
            "Можно создать не более " +
                    "$MAX_ACTIVE_REMINDERS активных напоминаний"
        }
    }


// -------------------------------------------------
// Отметить напоминание выполненным
// -------------------------------------------------

    suspend fun completeReminder(reminderId: Long) {

        database.withTransaction {

            val existing = reminderDao
                .getReminderById(reminderId)
                ?: throw IllegalStateException(
                    "Напоминание не найдено"
                )

            // Повторное нажатие ничего не меняет.
            if (existing.status == STATUS_COMPLETED) {
                return@withTransaction
            }

            when (existing.repeatType) {

                // ---------------------------------
                // Однократное напоминание
                // ---------------------------------

                REPEAT_ONCE -> {

                    val updatedRows = reminderDao.updateReminder(
                        existing.copy(
                            status = STATUS_COMPLETED,
                            snoozedUntilDate = null
                        )
                    )

                    check(updatedRows == 1) {
                        "Не удалось завершить напоминание"
                    }
                }

                // ---------------------------------
                // Повторение по пробегу
                // ---------------------------------

                REPEAT_KM -> {

                    val interval = existing.repeatInterval
                        ?: throw IllegalStateException(
                            "Не указан интервал повторения"
                        )

                    check(interval > 0) {
                        "Интервал должен быть больше нуля"
                    }

                    val oldTarget = existing.targetMileage
                        ?: throw IllegalStateException(
                            "Не указан пробег напоминания"
                        )

                    val currentMileage = reminderDao
                        .getCarMileage(existing.carId)
                        ?: throw IllegalStateException(
                            "Автомобиль не найден"
                        )

                    // Вычисляем количество циклов,
                    // необходимых для перехода
                    // за текущий пробег.
                    val steps = if (currentMileage >= oldTarget) {

                        (
                                currentMileage.toLong() -
                                        oldTarget.toLong()
                                ) / interval.toLong() + 1L

                    } else {

                        1L
                    }

                    val nextMileage =
                        oldTarget.toLong() +
                                steps * interval.toLong()

                    check(nextMileage <= Int.MAX_VALUE) {
                        "Следующий пробег слишком большой"
                    }

                    val updatedRows = reminderDao.updateReminder(
                        existing.copy(
                            targetMileage = nextMileage.toInt(),
                            status = STATUS_ACTIVE,
                            notificationSent = false,
                            snoozedUntilDate = null
                        )
                    )

                    check(updatedRows == 1) {
                        "Не удалось перенести напоминание"
                    }
                }

                // ---------------------------------
                // Повторение по месяцам
                // ---------------------------------

                REPEAT_MONTHS -> {

                    val interval = existing.repeatInterval
                        ?: throw IllegalStateException(
                            "Не указан интервал повторения"
                        )

                    check(interval > 0) {
                        "Интервал должен быть больше нуля"
                    }

                    val oldDate = existing.targetDate
                        ?: throw IllegalStateException(
                            "Не указана дата напоминания"
                        )

                    val today = LocalDate.now()

                    // Первая дата следующего цикла.
                    var nextDate = LocalDate.parse(oldDate)
                        .plusMonths(interval.toLong())

                    // Если прошлые циклы уже просрочены,
                    // переходим к первой будущей дате.
                    while (!nextDate.isAfter(today)) {

                        nextDate = nextDate.plusMonths(
                            interval.toLong()
                        )
                    }

                    val updatedRows = reminderDao.updateReminder(
                        existing.copy(
                            targetDate = nextDate.toString(),
                            status = STATUS_ACTIVE,
                            notificationSent = false,
                            snoozedUntilDate = null
                        )
                    )

                    check(updatedRows == 1) {
                        "Не удалось перенести напоминание"
                    }
                }

                else -> {
                    throw IllegalStateException(
                        "Неизвестный тип повторения"
                    )
                }
            }
        }
    }


// -------------------------------------------------
// Отложить напоминание на 7 дней
// -------------------------------------------------

    suspend fun snoozeReminder(reminderId: Long) {

        database.withTransaction {

            val existing = reminderDao
                .getReminderById(reminderId)
                ?: throw IllegalStateException(
                    "Напоминание не найдено"
                )

            check(existing.status == STATUS_DUE) {
                "Отложить можно только наступившее напоминание"
            }

            val newDate = LocalDate.now()
                .plusDays(7)
                .toString()

            val updatedRows = reminderDao.updateReminder(
                existing.copy(
                    status = STATUS_ACTIVE,

                    // При повторной проверке до этой даты
                    // ReminderChecker пропустит запись.
                    snoozedUntilDate = newDate,

                    // После окончания отсрочки разрешаем
                    // новое системное уведомление.
                    notificationSent = false
                )
            )

            check(updatedRows == 1) {
                "Не удалось отложить напоминание"
            }
        }
    }


}
