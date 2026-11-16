
package com.example.autolog.data.repository

import androidx.room.withTransaction
import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.local.RefuelingDao
import com.example.autolog.data.model.Refueling
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeParseException

class RefuelingRepository(
    private val database: AutoLogDatabase,
    private val refuelingDao: RefuelingDao
) {

    // История заправок
    fun getRefuelingsByCar(
        carId: Long
    ): Flow<List<Refueling>> {
        return refuelingDao.getRefuelingsByCar(carId)
    }

    // Количество заправок
    fun getRefuelingCount(
        carId: Long
    ): Flow<Int> {
        return refuelingDao.getRefuelingCount(carId)
    }

    // Получение заправки по ID
    suspend fun getRefuelingById(
        id: Long
    ): Refueling? {
        return refuelingDao.getRefuelingById(id)
    }

    // Добавление или редактирование
    suspend fun saveRefueling(
        refueling: Refueling
    ) {

        // Проверяем дату
        val parsedDate = try {
            LocalDate.parse(refueling.date)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException(
                "Некорректная дата заправки"
            )
        }

        require(!parsedDate.isAfter(LocalDate.now())) {
            "Нельзя указать заправку в будущем"
        }

        // Проверяем количество топлива
        require(
            refueling.liters.isFinite() &&
                    refueling.liters > 0
        ) {
            "Количество топлива должно быть больше 0"
        }

        // Проверяем цену
        require(
            refueling.pricePerLiter.isFinite() &&
                    refueling.pricePerLiter > 0
        ) {
            "Цена за литр должна быть больше 0"
        }

        require(
            (refueling.liters *
                    refueling.pricePerLiter).isFinite()
        ) {
            "Некорректная стоимость заправки"
        }

        // Минимальный пробег
        require(refueling.mileage >= 1) {
            "Пробег должен быть не менее 1 км"
        }

        require(refueling.fuelType.isNotBlank()) {
            "Выберите тип топлива"
        }

        // Вся проверка и сохранение выполняются
        // внутри одной транзакции Room
        database.withTransaction {

            // Проверяем существование автомобиля
            val carMileage =
                refuelingDao.getCarMileage(refueling.carId)
                    ?: throw IllegalStateException(
                        "Автомобиль не найден"
                    )

            // Если редактируем существующую заправку,
            // проверяем её наличие в базе
            if (refueling.id != 0L) {

                val original =
                    refuelingDao.getRefuelingById(
                        refueling.id
                    ) ?: throw IllegalStateException(
                        "Заправка не найдена"
                    )

                require(
                    original.carId == refueling.carId
                ) {
                    "Нельзя перенести заправку " +
                            "к другому автомобилю"
                }
            }

            // Ищем заправку с такой же датой
            val duplicate =
                refuelingDao.findRefuelingOnDate(
                    carId = refueling.carId,
                    date = refueling.date,
                    excludeId = refueling.id
                )

            require(duplicate == null) {
                "На эту дату уже существует заправка " +
                        "данного автомобиля"
            }

            // Ищем предыдущую заправку
            val previous =
                refuelingDao.findPreviousRefueling(
                    carId = refueling.carId,
                    date = refueling.date,
                    excludeId = refueling.id
                )

            // Ищем следующую заправку
            val next =
                refuelingDao.findNextRefueling(
                    carId = refueling.carId,
                    date = refueling.date,
                    excludeId = refueling.id
                )

            // Нижняя граница от предыдущей записи
            if (previous != null) {

                require(
                    refueling.mileage >= previous.mileage
                ) {
                    "Пробег не может быть меньше " +
                            "${previous.mileage} км " +
                            "(заправка от ${previous.date})"
                }
            }

            // Верхняя граница от следующей записи
            if (next != null) {

                require(
                    refueling.mileage <= next.mileage
                ) {
                    "Пробег не может быть больше " +
                            "${next.mileage} км " +
                            "(заправка от ${next.date})"
                }
            }

            // Сохраняем заправку
            if (refueling.id == 0L) {

                refuelingDao.insertRefueling(refueling)

            } else {

                val updated =
                    refuelingDao.updateRefueling(refueling)

                check(updated == 1) {
                    "Не удалось обновить заправку"
                }
            }

            // Синхронизация пробега:
            // обновляем автомобиль только в сторону увеличения
            if (refueling.mileage > carMileage) {

                refuelingDao.increaseCarMileage(
                    carId = refueling.carId,
                    newMileage = refueling.mileage
                )
            }
        }
    }

    // Удаление заправки
    suspend fun deleteRefueling(
        refueling: Refueling
    ) {

        database.withTransaction {

            val existing =
                refuelingDao.getRefuelingById(refueling.id)
                    ?: throw IllegalStateException(
                        "Заправка уже удалена"
                    )

            require(
                existing.carId == refueling.carId
            ) {
                "Заправка принадлежит другому автомобилю"
            }

            val deleted =
                refuelingDao.deleteRefueling(existing)

            check(deleted == 1) {
                "Не удалось удалить заправку"
            }

            // При удалении заправки пробег
            // автомобиля НЕ уменьшаем
        }
    }
}
