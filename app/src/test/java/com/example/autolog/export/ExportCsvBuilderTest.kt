
package com.example.autolog.export

import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.model.Refueling
import com.example.autolog.data.model.Reminder
import com.example.autolog.data.repository.ExportData

import org.junit.Assert.*
import org.junit.Test

import java.nio.charset.StandardCharsets

class ExportCsvBuilderTest {

    private fun decode(bytes: ByteArray): String {

        return String(
            bytes,
            StandardCharsets.UTF_8
        ).removePrefix("\uFEFF")
    }

    private fun emptyData() = ExportData(
        selectedCarId = null,
        refuelings = emptyList(),
        maintenanceRecords = emptyList(),
        reminders = emptyList()
    )

    @Test
    fun exportsRefuelingFields() {

        val refueling = Refueling(
            id = 1L,
            carId = 2L,
            date = "2026-11-18",
            liters = 40.0,
            pricePerLiter = 62.5,
            mileage = 85000,
            fuelType = "АИ-95",
            isFullTank = true
        )

        val data = emptyData().copy(
            refuelings = listOf(refueling)
        )

        val csv = decode(
            ExportCsvBuilder.buildRefuelings(data)
        )

        assertTrue(csv.contains("ID автомобиля"))
        assertTrue(csv.contains("2026-11-18"))
        assertTrue(csv.contains("40.00"))
        assertTrue(csv.contains("62.50"))
        assertTrue(csv.contains("2500.00"))
        assertTrue(csv.contains("85000"))
        assertTrue(csv.contains("АИ-95"))
        assertTrue(csv.contains("Полный бак"))
    }

    @Test
    fun exportsMaintenanceFields() {

        val maintenance = Maintenance(
            id = 1L,
            carId = 3L,
            date = "2026-11-20",
            category = "Замена масла",
            mileage = 90000,
            cost = 4500.0,
            serviceName = "Автосервис, Центр",
            comment = "Заменили масло и фильтр"
        )

        val data = emptyData().copy(
            maintenanceRecords = listOf(maintenance)
        )

        val csv = decode(
            ExportCsvBuilder.buildMaintenance(data)
        )

        assertTrue(csv.contains("Замена масла"))
        assertTrue(csv.contains("90000"))
        assertTrue(csv.contains("4500.00"))
        assertTrue(csv.contains("\"Автосервис, Центр\""))
        assertTrue(csv.contains("Заменили масло и фильтр"))
    }

    @Test
    fun exportsReminderFields() {

        val reminder = Reminder(
            id = 1L,
            carId = 4L,
            category = "Страховка",
            message = "Продлить ОСАГО",
            conditionType = "DATE",
            targetDate = "2026-12-15",
            repeatType = "EVERY_MONTHS",
            repeatInterval = 12,
            status = "ACTIVE"
        )

        val data = emptyData().copy(
            reminders = listOf(reminder)
        )

        val csv = decode(
            ExportCsvBuilder.buildReminders(data)
        )

        assertTrue(csv.contains("Страховка"))
        assertTrue(csv.contains("Продлить ОСАГО"))
        assertTrue(csv.contains("По дате"))
        assertTrue(csv.contains("2026-12-15"))
        assertTrue(csv.contains("Каждые N месяцев"))
        assertTrue(csv.contains("12"))
        assertTrue(csv.contains("Ожидает"))
    }

    @Test
    fun exportsOnlyHeadersWhenDataIsEmpty() {

        val data = emptyData()

        val refuelings = decode(
            ExportCsvBuilder.buildRefuelings(data)
        )

        val maintenance = decode(
            ExportCsvBuilder.buildMaintenance(data)
        )

        val reminders = decode(
            ExportCsvBuilder.buildReminders(data)
        )

        assertEquals(1, refuelings.lines().count {
            it.isNotBlank()
        })

        assertEquals(1, maintenance.lines().count {
            it.isNotBlank()
        })

        assertEquals(1, reminders.lines().count {
            it.isNotBlank()
        })
    }

    @Test
    fun preservesRecordsOfDifferentCars() {

        val first = Refueling(
            carId = 1L,
            date = "2026-11-18",
            liters = 20.0,
            pricePerLiter = 60.0,
            mileage = 10000,
            fuelType = "АИ-95"
        )

        val second = Refueling(
            carId = 2L,
            date = "2026-11-19",
            liters = 30.0,
            pricePerLiter = 61.0,
            mileage = 20000,
            fuelType = "АИ-92"
        )

        val data = emptyData().copy(
            refuelings = listOf(first, second)
        )

        val csv = decode(
            ExportCsvBuilder.buildRefuelings(data)
        )

        assertTrue(csv.contains("1,2026-11-18"))
        assertTrue(csv.contains("2,2026-11-19"))
    }
}
