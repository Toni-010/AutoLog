
package com.example.autolog.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument

import com.example.autolog.data.model.Car
import com.example.autolog.data.repository.ExportData

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Генератор PDF-отчётов приложения AutoLog.
 *
 * Отчёт включает:
 * - сведения об автомобилях;
 * - итоговые расходы;
 * - таблицу заправок;
 * - таблицу ТО;
 * - напоминания.
 *
 * Поддерживается автоматическое создание
 * дополнительных страниц.
 */
object PdfReportBuilder {

    private val DATE_FORMAT =
        DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /**
     * Создаёт PDF и возвращает его содержимое.
     */
    fun build(
        data: ExportData,
        cars: List<Car>
    ): ByteArray {

        val document = PdfDocument()

        try {

            val writer = PageWriter(document)

            val carNames = cars.associate { car ->
                car.id to "${car.brand} ${car.model}"
            }

            val selectedCars = if (
                data.selectedCarId == null
            ) {
                cars
            } else {
                cars.filter {
                    it.id == data.selectedCarId
                }
            }

            // ----------------------------------
            // Заголовок отчёта
            // ----------------------------------

            writer.reportTitle(
                title = "AUTOLOG",
                subtitle = "Отчёт по эксплуатации автомобилей"
            )

            writer.paragraph(
                "Дата формирования: " +
                        LocalDate.now().format(DATE_FORMAT)
            )

            val reportScope =
                if (data.selectedCarId == null) {

                    "Все автомобили"

                } else {

                    carNames[data.selectedCarId]
                        ?: "Автомобиль №${data.selectedCarId}"
                }

            writer.paragraph(
                "Область отчёта: $reportScope"
            )

            // ----------------------------------
            // Сведения об автомобилях
            // ----------------------------------

            writer.section("Информация об автомобилях")

            if (selectedCars.isEmpty()) {

                writer.paragraph(
                    "Автомобили отсутствуют."
                )

            } else {

                selectedCars.forEach { car ->

                    writer.paragraph(
                        "${car.brand} ${car.model} " +
                                "(${car.year} г.) — " +
                                "${car.licensePlate}",
                        bold = true
                    )

                    writer.smallText(
                        "Пробег: ${car.mileage} км; " +
                                "топливо: ${car.fuelType}"
                    )

                    writer.space(5f)
                }
            }

            // ----------------------------------
            // Сводная статистика
            // ----------------------------------

            writer.section("Сводная статистика")

            writer.summaryBox(
                fuelCost = data.totalFuelExpenses,
                maintenanceCost =
                    data.totalMaintenanceExpenses,
                totalCost = data.totalExpenses,
                refuelingsCount = data.refuelingCount,
                maintenanceCount = data.maintenanceCount,
                remindersCount = data.reminderCount
            )

            // ----------------------------------
            // Таблица заправок
            // ----------------------------------

            writer.section("История заправок")

            if (data.refuelings.isEmpty()) {

                writer.paragraph(
                    "Заправок нет."
                )

            } else {

                val rows = data.refuelings.map { item ->

                    val carName =
                        carNames[item.carId]
                            ?: "Авто №${item.carId}"

                    val tankType =
                        if (item.isFullTank) {
                            "Полный бак"
                        } else {
                            "Частичная заправка"
                        }

                    PdfTableRow(
                        cells = listOf(
                            formatDate(item.date),

                            carName,

                            "${item.fuelType}\n" +
                                    "${number(item.liters)} л",

                            "${item.mileage}",

                            money(item.totalCost)
                        ),

                        detail =
                            "Цена за литр: " +
                                    "${money(item.pricePerLiter)}; " +
                                    "тип: $tankType"
                    )
                }

                writer.table(
                    headers = listOf(
                        "Дата",
                        "Автомобиль",
                        "Топливо",
                        "Пробег",
                        "Стоимость"
                    ),

                    widths = listOf(
                        72f,
                        106f,
                        105f,
                        73f,
                        155f
                    ),

                    rows = rows
                )
            }

            // ----------------------------------
            // Таблица ТО и ремонтов
            // ----------------------------------

            writer.section("ТО и ремонты")

            if (data.maintenanceRecords.isEmpty()) {

                writer.paragraph(
                    "Записей обслуживания нет."
                )

            } else {

                val rows = data.maintenanceRecords.map {
                        record ->

                    val carName =
                        carNames[record.carId]
                            ?: "Авто №${record.carId}"

                    val description = buildString {

                        append(
                            "СТО: ${record.serviceName}"
                        )

                        if (record.comment.isNotBlank()) {

                            append(
                                "; комментарий: ${record.comment}"
                            )
                        }
                    }

                    PdfTableRow(
                        cells = listOf(
                            formatDate(record.date),

                            carName,

                            record.category,

                            "${record.mileage}",

                            money(record.cost)
                        ),

                        detail = description
                    )
                }

                writer.table(
                    headers = listOf(
                        "Дата",
                        "Автомобиль",
                        "Работы",
                        "Пробег",
                        "Стоимость"
                    ),

                    widths = listOf(
                        72f,
                        106f,
                        125f,
                        73f,
                        135f
                    ),

                    rows = rows
                )
            }

            // ----------------------------------
            // Напоминания
            // ----------------------------------

            writer.section("Напоминания")

            if (data.reminders.isEmpty()) {

                writer.paragraph(
                    "Напоминания отсутствуют."
                )

            } else {

                data.reminders.forEachIndexed {
                        index, reminder ->

                    val carName =
                        carNames[reminder.carId]
                            ?: "Авто №${reminder.carId}"

                    val condition =
                        when (reminder.conditionType) {

                            "DATE" ->
                                "Дата: " +
                                        formatDate(
                                            reminder.targetDate
                                                .orEmpty()
                                        )

                            "MILEAGE" ->
                                "Пробег: " +
                                        "${reminder.targetMileage ?: "—"} км"

                            else ->
                                reminder.conditionType
                        }

                    val status =
                        when (reminder.status) {

                            "ACTIVE" -> "Ожидает"

                            "DUE" ->
                                "Требует выполнения"

                            "COMPLETED" -> "Выполнено"

                            else -> reminder.status
                        }

                    val repeat =
                        when (reminder.repeatType) {

                            "EVERY_KM" ->
                                "Каждые " +
                                        "${reminder.repeatInterval ?: "—"} км"

                            "EVERY_MONTHS" ->
                                "Каждые " +
                                        "${reminder.repeatInterval ?: "—"} мес."

                            else -> "Однократно"
                        }

                    val details = buildString {

                        append("Автомобиль: $carName")
                        append("\n")

                        append(reminder.message)
                        append("\n")

                        append(condition)
                        append("; статус: $status")
                        append("\n")

                        append("Повторение: $repeat")

                        reminder.snoozedUntilDate?.let {

                            append("\n")

                            append(
                                "Отложено до: " +
                                        formatDate(it)
                            )
                        }
                    }

                    writer.reminderCard(
                        title =
                            "${index + 1}. ${reminder.category}",
                        details = details
                    )
                }
            }

            writer.finish()

            return ByteArrayOutputStream().use {
                    output ->

                document.writeTo(output)
                output.toByteArray()
            }

        } finally {

            document.close()
        }
    }

    /**
     * Форматирует дату из YYYY-MM-DD
     * в DD.MM.YYYY.
     */
    private fun formatDate(value: String): String {

        return runCatching {

            LocalDate.parse(value)
                .format(DATE_FORMAT)

        }.getOrDefault(value)
    }

    private fun number(value: Double): String {

        return String.format(
            Locale.US,
            "%.2f",
            value
        )
    }

    private fun money(value: Double): String {

        return "${number(value)} руб."
    }

    /**
     * Одна строка PDF-таблицы.
     */
    private data class PdfTableRow(
        val cells: List<String>,
        val detail: String? = null
    )

    /**
     * Рисование страниц PDF.
     */
    private class PageWriter(
        private val document: PdfDocument
    ) {

        // A4 в приблизительных PDF-пунктах.
        private val pageWidth = 595
        private val pageHeight = 842

        private val margin = 42f
        private val contentWidth =
            pageWidth - margin * 2f

        private val bottomLimit = 785f

        // Цвета AutoLog.
        private val orange =
            Color.rgb(235, 132, 38)

        private val dark =
            Color.rgb(38, 38, 38)

        private val gray =
            Color.rgb(110, 110, 110)

        private val lightGray =
            Color.rgb(245, 245, 245)

        private val borderGray =
            Color.rgb(222, 222, 222)

        private val white = Color.WHITE

        private val paint = Paint(
            Paint.ANTI_ALIAS_FLAG
        )

        private var pageNumber = 0

        private var page: PdfDocument.Page? = null

        private lateinit var canvas: Canvas

        // Координата верхней границы
        // следующего текстового блока.
        private var y = 0f

        init {
            newPage()
        }

        // ----------------------------------
        // Управление страницами
        // ----------------------------------

        private fun newPage() {

            page?.let { oldPage ->

                drawFooter()
                document.finishPage(oldPage)
            }

            pageNumber++

            val info =
                PdfDocument.PageInfo.Builder(
                    pageWidth,
                    pageHeight,
                    pageNumber
                ).create()

            val newPage =
                document.startPage(info)

            page = newPage

            canvas = newPage.canvas
            canvas.drawColor(white)

            // Верхняя оранжевая линия.
            paint.color = orange
            paint.style = Paint.Style.FILL

            canvas.drawRect(
                margin,
                31f,
                pageWidth - margin,
                34f,
                paint
            )

            y = 48f
        }

        private fun drawFooter() {

            configurePaint(
                size = 9f,
                bold = false,
                color = gray
            )

            canvas.drawText(
                "AutoLog · Страница $pageNumber",
                margin,
                pageHeight - 28f,
                paint
            )
        }

        private fun ensureSpace(
            height: Float
        ): Boolean {

            if (y + height > bottomLimit) {

                newPage()
                return true
            }

            return false
        }

        private fun configurePaint(
            size: Float,
            bold: Boolean,
            color: Int
        ) {

            paint.style = Paint.Style.FILL
            paint.color = color
            paint.textSize = size

            paint.typeface =
                if (bold) {

                    Typeface.create(
                        Typeface.DEFAULT,
                        Typeface.BOLD
                    )

                } else {

                    Typeface.DEFAULT
                }
        }

        // ----------------------------------
        // Заголовки и обычный текст
        // ----------------------------------

        fun reportTitle(
            title: String,
            subtitle: String
        ) {

            textBlock(
                text = title,
                size = 25f,
                bold = true,
                color = orange,
                lineHeight = 32f
            )

            textBlock(
                text = subtitle,
                size = 14f,
                bold = true,
                color = dark,
                lineHeight = 20f
            )

            space(8f)
        }

        fun section(title: String) {

            ensureSpace(145f)

            space(13f)

            textBlock(
                text = title,
                size = 14f,
                bold = true,
                color = orange,
                lineHeight = 21f
            )

            space(5f)
        }

        fun paragraph(
            text: String,
            bold: Boolean = false
        ) {

            textBlock(
                text = text,
                size = 10f,
                bold = bold,
                color = dark,
                lineHeight = 15f
            )
        }

        fun smallText(text: String) {

            textBlock(
                text = text,
                size = 9f,
                bold = false,
                color = gray,
                lineHeight = 13f
            )
        }

        fun space(amount: Float) {

            ensureSpace(amount)
            y += amount
        }

        /**
         * Разбивает текст на строки,
         * учитывая доступную ширину.
         */
        private fun wrapLines(
            value: String,
            width: Float,
            size: Float,
            bold: Boolean
        ): List<String> {

            configurePaint(
                size = size,
                bold = bold,
                color = dark
            )

            val result = mutableListOf<String>()

            value.split("\n").forEach { source ->

                var remaining = source.trim()

                if (remaining.isEmpty()) {

                    result.add("")

                } else {

                    while (remaining.isNotEmpty()) {

                        val count = paint.breakText(
                            remaining,
                            true,
                            width,
                            null
                        ).coerceAtLeast(1)

                        var cut = count

                        if (count < remaining.length) {

                            val lastSpace =
                                remaining.substring(
                                    0,
                                    count
                                ).lastIndexOf(' ')

                            if (lastSpace > 0) {

                                cut = lastSpace
                            }
                        }

                        result.add(
                            remaining.substring(
                                0,
                                cut
                            ).trim()
                        )

                        remaining =
                            remaining.substring(cut)
                                .trimStart()
                    }
                }
            }

            return result
        }

        private fun textBlock(
            text: String,
            size: Float,
            bold: Boolean,
            color: Int,
            lineHeight: Float
        ) {

            val lines = wrapLines(
                value = text,
                width = contentWidth,
                size = size,
                bold = bold
            )

            lines.forEach { line ->

                ensureSpace(lineHeight)

                configurePaint(
                    size = size,
                    bold = bold,
                    color = color
                )

                // y хранит начало строки,
                // для Canvas нужна базовая линия.
                canvas.drawText(
                    line,
                    margin,
                    y + size,
                    paint
                )

                y += lineHeight
            }
        }

        // ----------------------------------
        // Блок итоговых расходов
        // ----------------------------------

        fun summaryBox(
            fuelCost: Double,
            maintenanceCost: Double,
            totalCost: Double,
            refuelingsCount: Int,
            maintenanceCount: Int,
            remindersCount: Int
        ) {

            val height = 114f

            ensureSpace(height + 8f)

            val top = y

            paint.color = lightGray

            canvas.drawRoundRect(
                margin,
                top,
                margin + contentWidth,
                top + height,
                9f,
                9f,
                paint
            )

            // Цветная полоса слева.
            paint.color = orange

            canvas.drawRect(
                margin,
                top + 8f,
                margin + 4f,
                top + height - 8f,
                paint
            )

            val x = margin + 15f

            drawAt(
                "Расходы на топливо: " +
                        money(fuelCost),
                x,
                top + 20f,
                10f,
                false,
                dark
            )

            drawAt(
                "ТО и ремонты: " +
                        money(maintenanceCost),
                x,
                top + 39f,
                10f,
                false,
                dark
            )

            drawAt(
                "ИТОГО: ${money(totalCost)}",
                x,
                top + 64f,
                15f,
                true,
                orange
            )

            drawAt(
                "Заправок: $refuelingsCount" +
                        "   |   ТО: $maintenanceCount" +
                        "   |   Напоминаний: $remindersCount",
                x,
                top + 94f,
                9f,
                false,
                gray
            )

            y += height + 6f
        }

        private fun drawAt(
            text: String,
            x: Float,
            baselineY: Float,
            size: Float,
            bold: Boolean,
            color: Int
        ) {

            configurePaint(
                size = size,
                bold = bold,
                color = color
            )

            canvas.drawText(
                text,
                x,
                baselineY,
                paint
            )
        }

        // ----------------------------------
        // Таблицы заправок и ТО
        // ----------------------------------

        fun table(
            headers: List<String>,
            widths: List<Float>,
            rows: List<PdfTableRow>
        ) {

            require(headers.size == widths.size) {
                "Неверная ширина таблицы"
            }

            require(
                kotlin.math.abs(
                    widths.sum() - contentWidth
                ) < 0.1f
            ) {
                "Ширина таблицы должна быть $contentWidth"
            }

            fun drawHeader() {

                val headerHeight = 28f
                ensureSpace(headerHeight)

                val top = y

                paint.color = orange

                canvas.drawRect(
                    margin,
                    top,
                    margin + contentWidth,
                    top + headerHeight,
                    paint
                )

                var x = margin

                headers.forEachIndexed { index, text ->

                    drawAt(
                        text = text,
                        x = x + 5f,
                        baselineY = top + 17f,
                        size = 9f,
                        bold = true,
                        color = white
                    )

                    x += widths[index]
                }

                y += headerHeight
            }

            drawHeader()

            rows.forEachIndexed { index, row ->

                require(row.cells.size == headers.size) {
                    "Количество ячеек не совпадает"
                }

                val cellLines =
                    row.cells.mapIndexed { cellIndex, value ->

                        wrapLines(
                            value = value,
                            width = widths[cellIndex] - 10f,
                            size = 9f,
                            bold = false
                        )
                    }

                val maxLines =
                    cellLines.maxOfOrNull {
                        it.size
                    } ?: 1

                val detailLines =
                    if (row.detail.isNullOrBlank()) {

                        emptyList()

                    } else {

                        wrapLines(
                            value = row.detail,
                            width = contentWidth - 14f,
                            size = 8.5f,
                            bold = false
                        )
                    }

                val mainHeight =
                    maxLines * 13f + 12f

                val detailHeight =
                    if (detailLines.isEmpty()) {
                        0f
                    } else {
                        detailLines.size * 12f + 7f
                    }

                val rowHeight =
                    mainHeight + detailHeight

                // Если строка не помещается,
                // новая страница начинается
                // с повторного заголовка.
                if (y + rowHeight > bottomLimit) {

                    newPage()
                    drawHeader()
                }

                val top = y

                // Чередование фона строк.
                paint.color =
                    if (index % 2 == 0) {
                        lightGray
                    } else {
                        white
                    }

                canvas.drawRect(
                    margin,
                    top,
                    margin + contentWidth,
                    top + rowHeight,
                    paint
                )

                var x = margin

                cellLines.forEachIndexed {
                        cellIndex, lines ->

                    lines.forEachIndexed {
                            lineIndex, line ->

                        drawAt(
                            text = line,
                            x = x + 5f,
                            baselineY =
                                top + 13f +
                                        lineIndex * 13f,
                            size = 9f,
                            bold = false,
                            color = dark
                        )
                    }

                    x += widths[cellIndex]
                }

                // Дополнительная строка:
                // цена топлива, тип заправки,
                // название сервиса и комментарий.
                detailLines.forEachIndexed {
                        lineIndex, line ->

                    drawAt(
                        text = line,
                        x = margin + 7f,
                        baselineY =
                            top + mainHeight +
                                    8f + lineIndex * 12f,
                        size = 8.5f,
                        bold = false,
                        color = gray
                    )
                }

                // Нижняя граница строки.
                paint.color = borderGray
                paint.strokeWidth = 0.5f

                canvas.drawLine(
                    margin,
                    top + rowHeight,
                    margin + contentWidth,
                    top + rowHeight,
                    paint
                )

                y += rowHeight
            }
        }

        // ----------------------------------
        // Компактные карточки напоминаний
        // ----------------------------------

        fun reminderCard(
            title: String,
            details: String
        ) {

            val titleLines = wrapLines(
                title,
                contentWidth - 24f,
                10f,
                true
            )

            val detailLines = wrapLines(
                details,
                contentWidth - 24f,
                9f,
                false
            )

            val height =
                14f +
                        titleLines.size * 15f +
                        detailLines.size * 13f +
                        12f

            ensureSpace(height + 6f)

            val top = y

            paint.color = lightGray

            canvas.drawRoundRect(
                margin,
                top,
                margin + contentWidth,
                top + height,
                6f,
                6f,
                paint
            )

            var cursorY = top + 15f

            titleLines.forEach { line ->

                drawAt(
                    text = line,
                    x = margin + 12f,
                    baselineY = cursorY,
                    size = 10f,
                    bold = true,
                    color = orange
                )

                cursorY += 15f
            }

            detailLines.forEach { line ->

                drawAt(
                    text = line,
                    x = margin + 12f,
                    baselineY = cursorY,
                    size = 9f,
                    bold = false,
                    color = dark
                )

                cursorY += 13f
            }

            y += height + 7f
        }

        // ----------------------------------
        // Завершение документа
        // ----------------------------------

        fun finish() {

            page?.let { currentPage ->

                drawFooter()

                document.finishPage(currentPage)

                page = null
            }
        }
    }
}
