
package com.example.autolog.notifications

import android.content.Context
import android.util.Log

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.model.Reminder

import java.time.LocalDate
import java.time.format.DateTimeParseException

class ReminderChecker(
    private val context: Context
) {

    private val database = AutoLogDatabase
        .getDatabase(context.applicationContext)

    private val reminderDao = database.reminderDao()

    suspend fun checkReminders() {

        // Получаем текущую дату телефона.
        val today = LocalDate.now()

        // Все активные и ожидающие выполнения записи.
        val reminders = reminderDao.getPendingReminders()

        for (reminder in reminders) {

            // Если напоминание отложено на будущую дату,
            // пока его не обрабатываем.
            val snoozedUntil = parseDate(
                reminder.snoozedUntilDate
            )

            if (
                snoozedUntil != null &&
                today.isBefore(snoozedUntil)
            ) {
                continue
            }

            val conditionReached = when (
                reminder.conditionType
            ) {

                "DATE" -> {

                    val target = parseDate(
                        reminder.targetDate
                    )

                    target != null &&
                            !today.isBefore(target)
                }

                "MILEAGE" -> {

                    val currentMileage = reminderDao
                        .getCarMileage(reminder.carId)

                    val targetMileage =
                        reminder.targetMileage

                    currentMileage != null &&
                            targetMileage != null &&
                            currentMileage >= targetMileage
                }

                else -> false
            }

            // Уже наступившее напоминание DUE
            // также обрабатываем: например,
            // если раньше не было разрешения
            // на системные уведомления.
            val isDue = reminder.status == "DUE" ||
                    conditionReached

            if (!isDue) {
                continue
            }

            // Меняем статус ACTIVE -> DUE.
            if (reminder.status == "ACTIVE") {

                reminderDao.markAsDue(reminder.id)
            }

            // Если уведомление уже было отправлено,
            // не отправляем его повторно.
            if (reminder.notificationSent) {
                continue
            }

            // Без разрешения статус DUE сохранится
            // в Room, а notificationSent останется false.
            if (!ReminderNotificationHelper.canNotify(context)) {
                continue
            }

            // Только один Worker должен получить
            // право на публикацию уведомления.
            val claimed = reminderDao
                .claimNotification(reminder.id)

            if (claimed != 1) {
                continue
            }

            try {

                // Получаем название автомобиля.
                val carName = reminderDao
                    .getCarName(reminder.carId)
                    ?: "Автомобиль"

                val sent = ReminderNotificationHelper.show(
                    context = context,
                    reminder = reminder,
                    carName = carName
                )

                if (!sent) {
                    reminderDao.releaseNotification(
                        reminder.id
                    )
                }

            } catch (e: Exception) {

                // В случае технической ошибки разрешаем
                // повторную попытку при следующей проверке.
                reminderDao.releaseNotification(reminder.id)

                Log.e(
                    "AutoLog",
                    "Не удалось отправить уведомление",
                    e
                )
            }
        }
    }

    private fun parseDate(value: String?): LocalDate? {

        if (value.isNullOrBlank()) return null

        return try {
            LocalDate.parse(value)
        } catch (e: DateTimeParseException) {
            null
        }
    }
}
