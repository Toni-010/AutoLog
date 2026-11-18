
package com.example.autolog.domain.calculator

import com.example.autolog.data.model.Refueling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelConsumptionCalculatorTest {

    @Test
    fun calculateConsumptionWithPartialRefueling() {

        // Три заправки:
        // полная -> частичная -> полная
        val refuelings = listOf(

            Refueling(
                id = 1,
                carId = 1,
                date = "2026-11-14",
                liters = 40.0,
                pricePerLiter = 60.0,
                mileage = 50000,
                fuelType = "АИ-95",
                isFullTank = true
            ),

            Refueling(
                id = 2,
                carId = 1,
                date = "2026-11-15",
                liters = 15.0,
                pricePerLiter = 60.0,
                mileage = 50250,
                fuelType = "АИ-95",
                isFullTank = false
            ),

            Refueling(
                id = 3,
                carId = 1,
                date = "2026-11-16",
                liters = 20.0,
                pricePerLiter = 60.0,
                mileage = 50500,
                fuelType = "АИ-95",
                isFullTank = true
            )
        )

        val result = FuelConsumptionCalculator.calculate(
            refuelings
        )

        // Ожидаем расход 7 л/100 км
        assertEquals(
            7.0,
            result.averageConsumption ?: 0.0,
            0.0001
        )

        assertEquals(500L, result.totalDistanceKm)
        assertEquals(35.0, result.totalFuelLiters, 0.0001)
        assertEquals(1, result.intervals.size)
    }

    @Test
    fun calculateWithoutTwoFullTanks() {

        // Одной полной заправки недостаточно.
        val refuelings = listOf(

            Refueling(
                id = 1,
                carId = 1,
                date = "2026-11-14",
                liters = 40.0,
                pricePerLiter = 60.0,
                mileage = 50000,
                fuelType = "АИ-95",
                isFullTank = true
            )
        )

        val result = FuelConsumptionCalculator.calculate(
            refuelings
        )

        // Результат отсутствует, а не равен нулю.
        assertNull(result.averageConsumption)
        assertEquals(0, result.intervals.size)
    }

    @Test
    fun calculateWithZeroDistance() {

        // Пробег между полными баками не изменился.
        val refuelings = listOf(

            Refueling(
                id = 1,
                carId = 1,
                date = "2026-11-14",
                liters = 40.0,
                pricePerLiter = 60.0,
                mileage = 50000,
                fuelType = "АИ-95",
                isFullTank = true
            ),

            Refueling(
                id = 2,
                carId = 1,
                date = "2026-11-15",
                liters = 10.0,
                pricePerLiter = 60.0,
                mileage = 50000,
                fuelType = "АИ-95",
                isFullTank = true
            )
        )

        val result = FuelConsumptionCalculator.calculate(
            refuelings
        )

        // Деления на ноль не происходит.
        assertNull(result.averageConsumption)
    }
}
