
package com.example.autolog.notifications

import android.content.Context

import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager

import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private const val PERIODIC_WORK_NAME =
        "autolog_periodic_reminder_check"

    private const val IMMEDIATE_WORK_NAME =
        "autolog_immediate_reminder_check"

    // Постоянная фоновая проверка.
    fun schedulePeriodic(context: Context) {

        val request =
            PeriodicWorkRequestBuilder<ReminderWorker>(
                15,
                TimeUnit.MINUTES
            ).build()

        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
    }

    // Разовая проверка.
    // Пригодится при запуске приложения,
    // возвращении из настроек Android
    // и изменении пробега автомобиля.
    fun checkNow(context: Context) {

        val request =
            OneTimeWorkRequestBuilder<ReminderWorker>()
                .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
    }
}
