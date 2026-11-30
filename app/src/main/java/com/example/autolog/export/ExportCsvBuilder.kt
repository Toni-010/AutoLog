
package com.example.autolog.export

import com.example.autolog.data.repository.ExportData

import java.util.Locale

/**
 * Преобразует данные AutoLog в CSV.
 *
 * За правильное экранирование полей,
 * кодировку UTF-8 и BOM отвечает CsvExporter.
 */
object ExportCsvBuilder {

    // -----------------------------------------
    // 1. Экспорт истории заправок
    // -----------------------------------------

    fun buildRefuelings(
        data: ExportData
    ): ByteArray {

        val headers = listOf(
            "ID автомобиля",
            "Дата",
            "Объём топлива (л)",
            "Цена за литр (руб.)",
            "Общая стоимость (руб.)",
            "Пробег (км)",
            "Тип топлива",
            "Тип заправки"
        )

        val rows = data.refuelings.map { refueling ->

            listOf(
                refueling.carId.toString(),

                refueling.date,

                formatNumber(refueling.liters),

                formatNumber(refueling.pricePerLiter),

                formatNumber(refueling.totalCost),

                refueling.mileage.toString(),

                refueling.fuelType,

                if (refueling.isFullTank) {
                    "Полный бак"
                } else {
                    "Частичная заправка"
                }
            )
        }

        return CsvExporter.create(
            headers = headers,
            rows = rows
        )
    }

    // -----------------------------------------
    // 2. Экспорт ТО и ремонтов
    // -----------------------------------------

    fun buildMaintenance(
        data: ExportData
    ): ByteArray {

        val headers = listOf(
            "ID автомобиля",
            "Дата",
            "Тип работ",
            "Пробег (км)",
            "Стоимость (руб.)",
            "СТО / сервис",
            "Комментарий"
        )

        val rows = data.maintenanceRecords.map { record ->

            listOf(
                record.carId.toString(),

                record.date,

                record.category,

                record.mileage.toString(),

                formatNumber(record.cost),

                record.serviceName,

                record.comment
            )
        }

        return CsvExporter.create(
            headers = headers,
            rows = rows
        )
    }

    // -----------------------------------------
    // 3. Экспорт напоминаний
    // -----------------------------------------

    fun buildReminders(
        data: ExportData
    ): ByteArray {

        val headers = listOf(
            "ID автомобиля",
            "Категория",
            "Текст напоминания",
            "Условие",
            "Значение",
            "Повторяемость",
            "Интервал повторения",
            "Статус",
            "Отложено до"
        )

        val rows = data.reminders.map { reminder ->

            val conditionName = when (
                reminder.conditionType
            ) {

                "DATE" -> "По дате"

                "MILEAGE" -> "По пробегу"

                else -> reminder.conditionType
            }

            val conditionValue = when (
                reminder.conditionType
            ) {

                "DATE" ->
                    reminder.targetDate.orEmpty()

                "MILEAGE" ->
                    reminder.targetMileage
                        ?.toString()
                        .orEmpty()

                else -> ""
            }

            val repeatName = when (
                reminder.repeatType
            ) {

                "ONCE" -> "Однократно"

                "EVERY_KM" ->
                    "Каждые N км"

                "EVERY_MONTHS" ->
                    "Каждые N месяцев"

                else -> reminder.repeatType
            }

            val statusName = when (
                reminder.status
            ) {

                "ACTIVE" -> "Ожидает"

                "DUE" -> "Требует выполнения"

                "COMPLETED" -> "Выполнено"

                else -> reminder.status
            }

            listOf(
                reminder.carId.toString(),

                reminder.category,

                reminder.message,

                conditionName,

                conditionValue,

                repeatName,

                reminder.repeatInterval
                    ?.toString()
                    .orEmpty(),

                statusName,

                reminder.snoozedUntilDate.orEmpty()
            )
        }

        return CsvExporter.create(
            headers = headers,
            rows = rows
        )
    }

    // -----------------------------------------
    // Форматирование чисел
    // -----------------------------------------

    /**
     * Для CSV используем десятичную точку.
     *
     * Например:
     * 42.5
     * 3200.75
     *
     * Locale.US позволяет избежать зависимости
     * от языка устройства.
     */
    private fun formatNumber(
        value: Double
    ): String {

        return String.format(
            Locale.US,
            "%.2f",
            value
        )
    }
}
