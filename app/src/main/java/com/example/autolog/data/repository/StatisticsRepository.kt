
package com.example.autolog.data.repository

import com.example.autolog.data.local.RefuelingDao
import com.example.autolog.data.local.MaintenanceDao

import com.example.autolog.data.model.Refueling
import com.example.autolog.data.model.Maintenance

import com.example.autolog.domain.statistics.StatisticsCalculator
import com.example.autolog.domain.statistics.StatisticsPeriod
import com.example.autolog.domain.statistics.StatisticsResult

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class StatisticsRepository(
    private val refuelingDao: RefuelingDao,
    private val maintenanceDao: MaintenanceDao
) {

    // -----------------------------------------
    // Наблюдаем за всеми записями
    // -----------------------------------------

    private val allRefuelings: Flow<List<Refueling>> =
        refuelingDao.observeAllRefuelingsForStatistics()

    private val allMaintenance: Flow<List<Maintenance>> =
        maintenanceDao.observeAllMaintenanceForStatistics()

    // -----------------------------------------
    // Получаем готовую статистику
    // -----------------------------------------

    fun observeStatistics(
        period: Flow<StatisticsPeriod>,
        selectedCarId: Flow<Long?>
    ): Flow<StatisticsResult> {

        // combine объединяет четыре потока:
        //
        // 1. Заправки.
        // 2. Техническое обслуживание.
        // 3. Выбранный период.
        // 4. Выбранный автомобиль.
        //
        // Если изменится хотя бы один из них,
        // статистика будет пересчитана.

        return combine(
            allRefuelings,
            allMaintenance,
            period,
            selectedCarId
        ) { refuelings, maintenance, currentPeriod, carId ->

            StatisticsCalculator.calculate(
                refuelings = refuelings,
                maintenanceRecords = maintenance,
                period = currentPeriod,
                carId = carId
            )
        }
    }
}
