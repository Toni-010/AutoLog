
package com.example.autolog.data.repository

import com.example.autolog.data.local.AutoLogDatabase

import com.example.autolog.data.model.Refueling
import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.model.Reminder

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

import kotlinx.coroutines.flow.first

/**
 * Набор записей, подготовленных для экспорта.
 *
 * Все списки относятся к одному автомобилю,
 * если carId указан.
 *
 * Если carId == null, в списках находятся
 * записи всех автомобилей.
 */
data class ExportData(
    val selectedCarId: Long?,
    val refuelings: List<Refueling>,
    val maintenanceRecords: List<Maintenance>,
    val reminders: List<Reminder>
) {

    val refuelingCount: Int
        get() = refuelings.size

    val maintenanceCount: Int
        get() = maintenanceRecords.size

    val reminderCount: Int
        get() = reminders.size

    val totalFuelExpenses: Double
        get() = refuelings.sumOf { it.totalCost }

    val totalMaintenanceExpenses: Double
        get() = maintenanceRecords.sumOf { it.cost }

    val totalExpenses: Double
        get() = totalFuelExpenses + totalMaintenanceExpenses
}

/**
 * Repository для получения данных из Room.
 *
 * Он не создаёт файлы самостоятельно.
 * Его задача — получить и подготовить записи.
 *
 * За формат CSV отвечает CsvExporter.
 */
class ExportRepository(
    private val database: AutoLogDatabase
) {

    /**
     * Получает актуальные данные для экспорта.
     *
     * @param carId:
     *   null — все автомобили;
     *   ID — только выбранный автомобиль.
     */
    suspend fun loadExportData(
        carId: Long? = null
    ): ExportData = coroutineScope {

        require(carId == null || carId > 0) {
            "Некорректный идентификатор автомобиля"
        }

        // ------------------------------------
        // Заправки
        // ------------------------------------

        val refuelingsDeferred = async {

            database.refuelingDao()
                .observeAllRefuelingsForStatistics()
                .first()
        }

        // ------------------------------------
        // ТО и ремонты
        // ------------------------------------

        val maintenanceDeferred = async {

            database.maintenanceDao()
                .observeAllMaintenanceForStatistics()
                .first()
        }

        // ------------------------------------
        // Напоминания
        // ------------------------------------

        val remindersDeferred = async {

            database.reminderDao()
                .getAllReminders()
                .first()
        }

        // Дожидаемся результатов Room.
        val allRefuelings = refuelingsDeferred.await()
        val allMaintenance = maintenanceDeferred.await()
        val allReminders = remindersDeferred.await()

        // ------------------------------------
        // Фильтрация по автомобилю
        // ------------------------------------

        val selectedRefuelings = allRefuelings.filter {
            carId == null || it.carId == carId
        }

        val selectedMaintenance = allMaintenance.filter {
            carId == null || it.carId == carId
        }

        val selectedReminders = allReminders.filter {
            carId == null || it.carId == carId
        }

        // ------------------------------------
        // Подготавливаем результат
        // ------------------------------------

        ExportData(
            selectedCarId = carId,

            refuelings = selectedRefuelings
                .sortedWith(
                    compareBy<Refueling> { it.date }
                        .thenBy { it.id }
                ),

            maintenanceRecords = selectedMaintenance
                .sortedWith(
                    compareBy<Maintenance> { it.date }
                        .thenBy { it.id }
                ),

            reminders = selectedReminders
                .sortedBy { it.id }
        )
    }
}
