
package com.example.autolog.domain.calculator

import com.example.autolog.data.model.Refueling

// Результат расчёта для одного интервала
// между двумя полными заправками.
data class ConsumptionInterval(
    val startDate: String,
    val endDate: String,
    val startMileage: Int,
    val endMileage: Int,
    val distanceKm: Int,
    val fuelLiters: Double,
    val consumptionPer100Km: Double
)

// Общий результат расчёта для автомобиля.
data class FuelConsumptionResult(
    // Средний расход за все подходящие интервалы.
    // null означает, что данных недостаточно.
    val averageConsumption: Double?,

    // Общий пройденный путь в подходящих интервалах.
    val totalDistanceKm: Long,

    // Общее количество топлива в этих интервалах.
    val totalFuelLiters: Double,

    // Расход отдельно по каждому интервалу.
    val intervals: List<ConsumptionInterval>
)

object FuelConsumptionCalculator {

    // Главная функция расчёта.
    fun calculate(
        refuelings: List<Refueling>
    ): FuelConsumptionResult {

        // Сортируем все заправки по дате.
        // Дата хранится как ГГГГ-ММ-ДД,
        // поэтому строковая сортировка корректна.
        val sortedRefuelings = refuelings.sortedBy {
            it.date
        }

        // Находим позиции полных заправок.
        val fullTankIndices = sortedRefuelings
            .indices
            .filter { index ->
                sortedRefuelings[index].isFullTank
            }

        // Список рассчитанных интервалов.
        val intervals = mutableListOf<ConsumptionInterval>()

        // Для расчёта нужны хотя бы две
        // полные заправки.
        if (fullTankIndices.size < 2) {

            return FuelConsumptionResult(
                averageConsumption = null,
                totalDistanceKm = 0L,
                totalFuelLiters = 0.0,
                intervals = emptyList()
            )
        }

        // Перебираем соседние полные заправки.
        for (i in 0 until fullTankIndices.size - 1) {

            val startIndex = fullTankIndices[i]
            val endIndex = fullTankIndices[i + 1]

            val start = sortedRefuelings[startIndex]
            val end = sortedRefuelings[endIndex]

            // Разница показаний одометра.
            val distance = end.mileage.toLong() -
                    start.mileage.toLong()

            // Если машина не проехала ни километра,
            // расчёт для этого интервала пропускаем.
            if (distance <= 0L) {
                continue
            }

            // Суммируем объём топлива:
            // - первую полную заправку НЕ включаем;
            // - промежуточные частичные включаем;
            // - конечную полную включаем.
            var totalLiters = 0.0

            for (index in (startIndex + 1)..endIndex) {
                totalLiters += sortedRefuelings[index].liters
            }

            // Защита от некорректного объёма.
            if (!totalLiters.isFinite() || totalLiters <= 0) {
                continue
            }

            // Расход топлива в литрах на 100 км.
            val consumption =
                totalLiters / distance * 100.0

            if (!consumption.isFinite()) {
                continue
            }

            // Сохраняем результат интервала.
            intervals.add(
                ConsumptionInterval(
                    startDate = start.date,
                    endDate = end.date,
                    startMileage = start.mileage,
                    endMileage = end.mileage,
                    distanceKm = distance.toInt(),
                    fuelLiters = totalLiters,
                    consumptionPer100Km = consumption
                )
            )
        }

        // Если подходящих интервалов нет,
        // возвращаем отсутствие результата.
        if (intervals.isEmpty()) {

            return FuelConsumptionResult(
                averageConsumption = null,
                totalDistanceKm = 0L,
                totalFuelLiters = 0.0,
                intervals = emptyList()
            )
        }

        // Суммарный путь по всем интервалам.
        val totalDistance = intervals.sumOf {
            it.distanceKm.toLong()
        }

        // Суммарное топливо по всем интервалам.
        val totalFuel = intervals.sumOf {
            it.fuelLiters
        }

        // Средний расход за всю подходящую историю.
        val average = totalFuel / totalDistance * 100.0

        return FuelConsumptionResult(
            averageConsumption = average,
            totalDistanceKm = totalDistance,
            totalFuelLiters = totalFuel,
            intervals = intervals
        )
    }
}
