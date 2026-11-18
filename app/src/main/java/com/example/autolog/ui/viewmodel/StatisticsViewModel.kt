
package com.example.autolog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.example.autolog.data.repository.StatisticsRepository

import com.example.autolog.domain.statistics.StatisticsCalculator
import com.example.autolog.domain.statistics.StatisticsPeriod
import com.example.autolog.domain.statistics.StatisticsResult

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

import java.time.LocalDate

class StatisticsViewModel(
    private val repository: StatisticsRepository
) : ViewModel() {

    // -----------------------------------------
    // Выбранный автомобиль
    // -----------------------------------------

    // null = статистика всех автомобилей.
    private val _selectedCarId =
        MutableStateFlow<Long?>(null)

    val selectedCarId: StateFlow<Long?> =
        _selectedCarId.asStateFlow()

    // -----------------------------------------
    // Выбранный период
    // -----------------------------------------

    // При первом открытии статистики
    // показываем текущий месяц.
    private val _selectedPeriod =
        MutableStateFlow(
            StatisticsPeriod.currentMonth()
        )

    val selectedPeriod: StateFlow<StatisticsPeriod> =
        _selectedPeriod.asStateFlow()

    // -----------------------------------------
    // Результат расчёта
    // -----------------------------------------

    // Repository объединяет данные Room
    // и параметры фильтрации.
    //
    // stateIn сохраняет результат как StateFlow,
    // удобный для Jetpack Compose.
    val statistics: StateFlow<StatisticsResult> =
        repository.observeStatistics(
            period = selectedPeriod,
            selectedCarId = selectedCarId
        ).stateIn(
            scope = viewModelScope,

            started =
                SharingStarted.WhileSubscribed(5000),

            initialValue =
                StatisticsCalculator.calculate(
                    refuelings = emptyList(),
                    maintenanceRecords = emptyList(),
                    period = _selectedPeriod.value,
                    carId = null
                )
        )

    // -----------------------------------------
    // Выбор автомобиля
    // -----------------------------------------

    fun selectCar(carId: Long?) {

        _selectedCarId.value = carId
    }

    // -----------------------------------------
    // Выбор текущего месяца
    // -----------------------------------------

    fun selectCurrentMonth() {

        _selectedPeriod.value =
            StatisticsPeriod.currentMonth(
                LocalDate.now()
            )
    }

    // -----------------------------------------
    // Выбор текущего квартала
    // -----------------------------------------

    fun selectCurrentQuarter() {

        _selectedPeriod.value =
            StatisticsPeriod.currentQuarter(
                LocalDate.now()
            )
    }

    // -----------------------------------------
    // Выбор текущего года
    // -----------------------------------------

    fun selectCurrentYear() {

        _selectedPeriod.value =
            StatisticsPeriod.currentYear(
                LocalDate.now()
            )
    }

    // -----------------------------------------
    // Выбор произвольного периода
    // -----------------------------------------

    fun selectCustomPeriod(
        startDate: LocalDate,
        endDate: LocalDate
    ) {

        require(!endDate.isBefore(startDate)) {
            "Дата окончания не может быть " +
                    "раньше даты начала"
        }

        _selectedPeriod.value = StatisticsPeriod(
            startDate = startDate,
            endDate = endDate
        )
    }
}
