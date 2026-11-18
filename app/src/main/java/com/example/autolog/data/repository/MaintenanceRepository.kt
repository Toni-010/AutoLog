
package com.example.autolog.data.repository

import androidx.room.withTransaction

import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.local.MaintenanceDao
import com.example.autolog.data.model.Maintenance

import kotlinx.coroutines.flow.Flow

import java.time.LocalDate
import java.time.format.DateTimeParseException

class MaintenanceRepository(
    private val database: AutoLogDatabase,
    private val maintenanceDao: MaintenanceDao
) {

    companion object {

        // Максимальное количество записей
        // обслуживания для одного автомобиля
        private const val MAX_RECORDS_PER_CAR = 5000

        // Доступные типы работ
        val CATEGORIES = listOf(
            "Замена масла",
            "Замена фильтров",
            "ТО",
            "Ремонт двигателя",
            "Ремонт подвески",
            "Шиномонтаж",
            "Другое"
        )
    }

    // Получить историю обслуживания автомобиля
    fun getMaintenanceByCar(
        carId: Long
    ): Flow<List<Maintenance>> {

        return maintenanceDao.getMaintenanceByCar(carId)
    }

    // Получить конкретную запись
    suspend fun getMaintenanceById(
        id: Long
    ): Maintenance? {

        return maintenanceDao.getMaintenanceById(id)
    }

    // -----------------------------------------
    // Добавление или редактирование обслуживания
    // -----------------------------------------

    suspend fun saveMaintenance(
        maintenance: Maintenance
    ) {

        // Проверка автомобиля
        require(maintenance.carId > 0) {
            "Выберите автомобиль"
        }

        // Проверка даты
        val workDate = try {

            LocalDate.parse(maintenance.date)

        } catch (e: DateTimeParseException) {

            throw IllegalArgumentException(
                "Некорректная дата выполнения работ"
            )
        }

        require(!workDate.isAfter(LocalDate.now())) {
            "Дата работ не может быть в будущем"
        }

        // Проверка типа работ
        require(maintenance.category in CATEGORIES) {
            "Выберите корректный тип работ"
        }

        // Проверка пробега
        // Не сравниваем с другими записями ТО
        // или текущим пробегом автомобиля.
        require(maintenance.mileage >= 1) {
            "Пробег должен быть не менее 1 км"
        }

        // Проверка стоимости
        require(
            maintenance.cost.isFinite() &&
                    maintenance.cost >= 0.0
        ) {
            "Стоимость не может быть отрицательной"
        }

        // Проверка названия сервиса
        require(maintenance.serviceName.isNotBlank()) {
            "Укажите название СТО или сервиса"
        }

        // Все операции выполняются в одной транзакции:
        // либо сохраняется всё, либо ничего.
        database.withTransaction {

            // Проверяем существование автомобиля
            check(
                maintenanceDao.carExists(maintenance.carId)
            ) {
                "Автомобиль не найден"
            }

            if (maintenance.id == 0L) {

                // ---------------------------------
                // Добавляем новую запись
                // ---------------------------------

                val count = maintenanceDao
                    .getMaintenanceCount(maintenance.carId)

                check(count < MAX_RECORDS_PER_CAR) {
                    "Достигнут лимит: 5000 записей " +
                            "обслуживания на автомобиль"
                }

                maintenanceDao.insertMaintenance(
                    maintenance.copy(
                        serviceName =
                            maintenance.serviceName.trim(),
                        comment = maintenance.comment.trim()
                    )
                )

            } else {

                // ---------------------------------
                // Редактируем существующую запись
                // ---------------------------------

                val existing = maintenanceDao
                    .getMaintenanceById(maintenance.id)

                check(existing != null) {
                    "Запись обслуживания не найдена"
                }

                // Если запись переносится на другой
                // автомобиль, проверяем его лимит.
                if (existing.carId != maintenance.carId) {

                    val count = maintenanceDao
                        .getMaintenanceCount(maintenance.carId)

                    check(count < MAX_RECORDS_PER_CAR) {
                        "Достигнут лимит: 5000 записей " +
                                "обслуживания на автомобиль"
                    }
                }

                val updatedRows =
                    maintenanceDao.updateMaintenance(
                        maintenance.copy(
                            serviceName =
                                maintenance.serviceName.trim(),
                            comment = maintenance.comment.trim()
                        )
                    )

                check(updatedRows == 1) {
                    "Не удалось обновить запись обслуживания"
                }
            }

            // ---------------------------------
            // НОВОЕ: синхронизация пробега
            // ---------------------------------

            // После успешного сохранения ТО пытаемся
            // увеличить текущий пробег автомобиля.
            //
            // Если пробег ТО больше текущего,
            // база обновит пробег автомобиля.
            //
            // Если меньше или равен — ничего
            // не изменится.
            maintenanceDao.increaseCarMileage(
                carId = maintenance.carId,
                newMileage = maintenance.mileage
            )
        }
    }

    // -----------------------------------------
    // Удаление обслуживания
    // -----------------------------------------

    suspend fun deleteMaintenance(
        maintenance: Maintenance
    ) {

        database.withTransaction {

            val existing = maintenanceDao
                .getMaintenanceById(maintenance.id)

            check(existing != null) {
                "Запись обслуживания уже удалена"
            }

            val deletedRows = maintenanceDao
                .deleteMaintenance(existing)

            check(deletedRows == 1) {
                "Не удалось удалить запись обслуживания"
            }

            // Пробег автомобиля при удалении
            // записи обслуживания не уменьшаем.
        }
    }
}
