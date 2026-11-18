
package com.example.autolog.notifications

import android.content.Context
import android.util.Log

import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

import kotlinx.coroutines.CancellationException

class ReminderWorker(
    appContext: Context,
    workerParameters: WorkerParameters
) : CoroutineWorker(
    appContext,
    workerParameters
) {

    override suspend fun doWork(): Result {

        return try {

            val checker = ReminderChecker(
                applicationContext
            )

            checker.checkReminders()

            Result.success()

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            Log.e(
                "AutoLog",
                "Ошибка проверки напоминаний",
                e
            )

            Result.retry()
        }
    }
}
