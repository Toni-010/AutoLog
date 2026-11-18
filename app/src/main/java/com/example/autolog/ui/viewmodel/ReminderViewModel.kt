
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.example.autolog.data.model.Reminder
import com.example.autolog.data.repository.ReminderRepository

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class ReminderViewModel(
    private val repository: ReminderRepository,
    private val carId: Long
) : ViewModel() {

    // Напоминания текущего автомобиля.
    val reminders = repository
        .getRemindersByCar(carId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Создание или редактирование.
    suspend fun saveReminder(reminder: Reminder) {

        require(reminder.carId == carId) {
            "Напоминание относится к другому автомобилю"
        }

        repository.saveReminder(reminder)
    }

    // Удаление.
    suspend fun deleteReminder(reminder: Reminder) {

        require(reminder.carId == carId) {
            "Напоминание относится к другому автомобилю"
        }

        repository.deleteReminder(reminder)
    }

    // НОВОЕ:
    // Отметить напоминание выполненным.
    suspend fun completeReminder(reminder: Reminder) {

        require(reminder.carId == carId) {
            "Напоминание относится к другому автомобилю"
        }

        repository.completeReminder(reminder.id)
    }

    // НОВОЕ:
    // Отложить напоминание на 7 дней.
    suspend fun snoozeReminder(reminder: Reminder) {

        require(reminder.carId == carId) {
            "Напоминание относится к другому автомобилю"
        }

        repository.snoozeReminder(reminder.id)
    }
}
