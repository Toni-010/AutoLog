
package com.example.autolog.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

import com.example.autolog.data.model.Reminder

object ReminderNotificationHelper {

    private const val CHANNEL_ID = "autolog_reminders"

    // Создание канала уведомлений Android.
    fun createChannel(context: Context) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Напоминания AutoLog",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description =
                    "Напоминания о ТО, страховке и пробеге"
            }

            val manager = context.getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    // Проверяем, может ли приложение
    // показывать системные уведомления.
    fun canNotify(context: Context): Boolean {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU
        ) {

            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) return false
        }

        return NotificationManagerCompat
            .from(context)
            .areNotificationsEnabled()
    }

    // Показать уведомление.
    // Возвращает true, если Android принял запрос
    // на его публикацию без исключения.
    fun show(
        context: Context,
        reminder: Reminder,
        carName: String
    ): Boolean {

        if (!canNotify(context)) {
            return false
        }

        createChannel(context)

        val conditionText = if (
            reminder.conditionType == "DATE"
        ) {
            "Наступила дата ${reminder.targetDate}"
        } else {
            "Достигнут пробег ${reminder.targetMileage} км"
        }

        val title = "${reminder.category} · $carName"

        val message = "${reminder.message}\n$conditionText"

        val builder = NotificationCompat.Builder(
            context,
            CHANNEL_ID
        )
            .setSmallIcon(
                android.R.drawable.ic_dialog_info
            )
            .setContentTitle(title)
            .setContentText(reminder.message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        // По нажатию на уведомление открываем
        // приложение AutoLog.
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)

        if (launchIntent != null) {

            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            )

            val pendingIntent = PendingIntent.getActivity(
                context,
                reminder.id.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                        PendingIntent.FLAG_IMMUTABLE
            )

            builder.setContentIntent(pendingIntent)
        }

        return try {

            NotificationManagerCompat
                .from(context)
                .notify(
                    reminder.id.hashCode(),
                    builder.build()
                )

            true

        } catch (e: SecurityException) {

            false
        }
    }
}
