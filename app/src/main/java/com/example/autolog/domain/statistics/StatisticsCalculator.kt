
package com.example.autolog.domain.statistics

import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.model.Refueling
import com.example.autolog.domain.calculator.FuelConsumptionCalculator

import java.time.LocalDate
import java.time.YearMonth

// ---------------------------------------------
// Период статистики
// ---------------------------------------------

data class StatisticsPeriod(
    val startDate: LocalDate,
    val endDate: LocalDate
) {

    init {
        require(!endDate.isBefore(startDate)) {
            "Дата окончания раньше даты начала"
        }
    }

    companion object {

        // Текущий месяц
        fun currentMonth(
            today: LocalDate = LocalDate.now()
        ): StatisticsPeriod {

            return StatisticsPeriod(
                startDate = today.withDayOfMonth(1),
                endDate = today
                    .withDayOfMonth(today.lengthOfMonth())
            )
        }

        // Текущий квартал
        fun currentQuarter(
            today: LocalDate = LocalDate.now()
        ): StatisticsPeriod {

            val firstMonth = (
                    (today.monthValue - 1) / 3
                    ) * 3 + 1

            val start = LocalDate.of(
                today.year,
                firstMonth,
                1
            )

            val end = start
                .plusMonths(3)
                .minusDays(1)

            return StatisticsPeriod(start, end)
        }

        // Текущий год
        fun currentYear(
            today: LocalDate = LocalDate.now()
        ): StatisticsPeriod {

            return StatisticsPeriod(
                startDate = LocalDate.of(
                    today.year, 1, 1
                ),
                endDate = LocalDate.of(
                    today.year, 12, 31
                )
            )
        }
    }

    // Проверка, входит ли дата в период.
    // Границы включаются.
    fun contains(date: String): Boolean {

        val value = try {
            LocalDate.parse(date)
        } catch (e: Exception) {
            return false
        }

        return !value.isBefore(startDate) &&
                !value.isAfter(endDate)
    }
}

// ---------------------------------------------
// Расходы за один месяц
// ---------------------------------------------

data class MonthlyExpenses(
    val month: YearMonth,
    val fuelExpenses: Double,
    val maintenanceExpenses: Double
) {

    val totalExpenses: Double
        get() = fuelExpenses + maintenanceExpenses
}

// ---------------------------------------------
// Точка графика расхода топлива
// ---------------------------------------------

data class ConsumptionPoint(
    val carId: Long,
    val date: String,
    val distanceKm: Int,
    val fuelLiters: Double,
    val consumptionPer100Km: Double
)

// ---------------------------------------------
// Результат расчёта статистики
// ---------------------------------------------

data class StatisticsResult(

    val period: StatisticsPeriod,

    // null означает все автомобили.
    val selectedCarId: Long?,

    // Расходы
    val fuelExpenses: Double,
    val maintenanceExpenses: Double,

    // Количество записей
    val refuelingCount: Int,
    val maintenanceCount: Int,

    // Пробег по наблюдениям за период.
    val observedDistanceKm: Long,

    // Пробег, использованный для расчёта
    // расхода между полными баками.
    val consumptionDistanceKm: Long,

    // Средний расход, л/100 км.
    // null, если нет подходящих интервалов.
    val averageConsumption: Double?,

    // Расходы для столбчатого графика
    val monthlyExpenses: List<MonthlyExpenses>,

    // Точки линейного графика расхода
    val consumptionPoints: List<ConsumptionPoint>
) {

    val totalExpenses: Double
        get() = fuelExpenses + maintenanceExpenses
}

// ---------------------------------------------
// Калькулятор статистики
// ---------------------------------------------

object StatisticsCalculator {

    fun calculate(
        refuelings: List<Refueling>,
        maintenanceRecords: List<Maintenance>,
        period: StatisticsPeriod,
        carId: Long? = null
    ): StatisticsResult {

        // =====================================
        // 1. Выбираем нужный автомобиль
        // =====================================

        val selectedRefuelings = refuelings.filter {

            carId == null || it.carId == carId
        }

        val selectedMaintenance = maintenanceRecords.filter {

            carId == null || it.carId == carId
        }

        // =====================================
        // 2. Отбираем записи за период
        // =====================================

        val periodRefuelings = selectedRefuelings.filter {

            period.contains(it.date)
        }

        val periodMaintenance = selectedMaintenance.filter {

            period.contains(it.date)
        }

        // =====================================
        // 3. Рассчитываем расходы
        // =====================================

        val fuelExpenses = periodRefuelings.sumOf {
            it.totalCost
        }

        val maintenanceExpenses = periodMaintenance.sumOf {
            it.cost
        }

        // =====================================
        // 4. Рассчитываем наблюдаемый пробег
        // =====================================

        // Берём записи с показаниями одометра
        // из заправок и технического обслуживания.
        //
        // ВАЖНО:
        // Это оценка пробега по имеющимся записям,
        // а не показания одометра на начало
        // и конец периода.

        data class MileageObservation(
            val carId: Long,
            val date: String,
            val mileage: Int
        )

        val observations = mutableListOf<MileageObservation>()

        periodRefuelings.forEach {

            observations.add(
                MileageObservation(
                    carId = it.carId,
                    date = it.date,
                    mileage = it.mileage
                )
            )
        }

        periodMaintenance.forEach {

            observations.add(
                MileageObservation(
                    carId = it.carId,
                    date = it.date,
                    mileage = it.mileage
                )
            )
        }

        // Считаем отдельно для каждой машины,
        // чтобы не смешивать разные одометры.
        val observedDistanceKm = observations
            .groupBy { it.carId }
            .values
            .sumOf { carObservations ->

                if (carObservations.size < 2) {

                    0L

                } else {

                    val sorted = carObservations.sortedWith(
                        compareBy<MileageObservation> {
                            it.date
                        }.thenBy {
                            it.mileage
                        }
                    )

                    val first = sorted.first()
                    val last = sorted.last()

                    (
                            last.mileage.toLong() -
                                    first.mileage.toLong()
                            ).coerceAtLeast(0L)
                }
            }

        // =====================================
        // 5. Рассчитываем расход топлива
        // =====================================

        // Используем уже проверенный калькулятор
        // FR-03 и его правило полных баков.
        //
        // ВАЖНО:
        // Сначала рассчитываем интервалы
        // по ВСЕЙ истории конкретной машины,
        // затем выбираем интервалы за период.
        //
        // Нельзя сначала отфильтровать заправки
        // за период: можно потерять начальную
        // полную заправку и получить неверный расход.

        val consumptionPoints = selectedRefuelings
            .groupBy { it.carId }
            .flatMap { (groupCarId, carRefuelings) ->

                val calculation =
                    FuelConsumptionCalculator.calculate(
                        carRefuelings
                    )

                calculation.intervals
                    .filter { interval ->

                        period.contains(interval.startDate) &&
                                period.contains(interval.endDate)
                    }
                    .map { interval ->

                        ConsumptionPoint(
                            carId = groupCarId,
                            date = interval.endDate,
                            distanceKm = interval.distanceKm,
                            fuelLiters = interval.fuelLiters,
                            consumptionPer100Km =
                                interval.consumptionPer100Km
                        )
                    }
            }
            .sortedWith(
                compareBy<ConsumptionPoint> {
                    it.date
                }.thenBy {
                    it.carId
                }
            )

        // Общий расход должен рассчитываться
        // по сумме литров и сумме километров,
        // а не средним арифметическим процентов.

        val consumptionDistanceKm = consumptionPoints.sumOf {
            it.distanceKm.toLong()
        }

        val totalConsumptionLiters = consumptionPoints.sumOf {
            it.fuelLiters
        }

        val averageConsumption = if (
            consumptionDistanceKm > 0
        ) {

            totalConsumptionLiters /
                    consumptionDistanceKm * 100.0

        } else {

            null
        }

        // =====================================
        // 6. Готовим помесячные расходы
        // =====================================

        val firstMonth = YearMonth.from(
            period.startDate
        )

        val lastMonth = YearMonth.from(
            period.endDate
        )

        val monthlyExpenses = mutableListOf<MonthlyExpenses>()

        var month = firstMonth

        while (!month.isAfter(lastMonth)) {

            val fuelForMonth = periodRefuelings
                .filter {
                    YearMonth.from(
                        LocalDate.parse(it.date)
                    ) == month
                }
                .sumOf { it.totalCost }

            val maintenanceForMonth = periodMaintenance
                .filter {
                    YearMonth.from(
                        LocalDate.parse(it.date)
                    ) == month
                }
                .sumOf { it.cost }

            monthlyExpenses.add(
                MonthlyExpenses(
                    month = month,
                    fuelExpenses = fuelForMonth,
                    maintenanceExpenses =
                        maintenanceForMonth
                )
            )

            month = month.plusMonths(1)
        }

        // =====================================
        // 7. Возвращаем результат
        // =====================================

        return StatisticsResult(
            period = period,
            selectedCarId = carId,

            fuelExpenses = fuelExpenses,
            maintenanceExpenses = maintenanceExpenses,

            refuelingCount = periodRefuelings.size,
            maintenanceCount = periodMaintenance.size,

            observedDistanceKm = observedDistanceKm,
            consumptionDistanceKm =
                consumptionDistanceKm,

            averageConsumption = averageConsumption,

            monthlyExpenses = monthlyExpenses,
            consumptionPoints = consumptionPoints
        )
    }
}
