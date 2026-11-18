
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

    // Все напоминания выбранного автомобиля.
    // Room автоматически обновит список при изменениях.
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

    // Удаление с ожиданием результата.
    suspend fun deleteReminder(reminder: Reminder) {

        require(reminder.carId == carId) {
            "Напоминание относится к другому автомобилю"
        }

        repository.deleteReminder(reminder)
    }
}
