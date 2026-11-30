
package com.example.autolog.export

import org.junit.Assert.*
import org.junit.Test

import java.nio.charset.StandardCharsets

class CsvExporterTest {

    /**
     * Преобразуем байты CSV в текст.
     * Убираем BOM для удобства сравнения.
     */
    private fun decodeCsv(
        bytes: ByteArray
    ): String {

        return String(
            bytes,
            StandardCharsets.UTF_8
        ).removePrefix("\uFEFF")
    }

    @Test
    fun createsCsvWithHeadersAndRows() {

        val result = CsvExporter.create(
            headers = listOf(
                "Дата",
                "Топливо",
                "Стоимость"
            ),

            rows = listOf(
                listOf(
                    "2026-11-18",
                    "АИ-95",
                    "3200.50"
                )
            )
        )

        assertEquals(
            "Дата,Топливо,Стоимость\r\n" +
                    "2026-11-18,АИ-95,3200.50\r\n",

            decodeCsv(result)
        )
    }

    @Test
    fun quotesFieldsContainingCommas() {

        val result = CsvExporter.create(
            headers = listOf("Сервис"),

            rows = listOf(
                listOf("Автосервис, Москва")
            )
        )

        assertEquals(
            "Сервис\r\n" +
                    "\"Автосервис, Москва\"\r\n",

            decodeCsv(result)
        )
    }

    @Test
    fun escapesDoubleQuotes() {

        val result = CsvExporter.create(
            headers = listOf("Комментарий"),

            rows = listOf(
                listOf("Сервис \"Авто\"")
            )
        )

        assertEquals(
            "Комментарий\r\n" +
                    "\"Сервис \"\"Авто\"\"\"\r\n",

            decodeCsv(result)
        )
    }

    @Test
    fun preservesLineBreaksInsideField() {

        val result = CsvExporter.create(
            headers = listOf("Комментарий"),

            rows = listOf(
                listOf("Замена масла\nЗамена фильтра")
            )
        )

        assertEquals(
            "Комментарий\r\n" +
                    "\"Замена масла\nЗамена фильтра\"\r\n",

            decodeCsv(result)
        )
    }

    @Test
    fun supportsRussianText() {

        val result = CsvExporter.create(
            headers = listOf("Автомобиль"),

            rows = listOf(
                listOf("Тойота Камри")
            )
        )

        assertTrue(
            decodeCsv(result).contains(
                "Тойота Камри"
            )
        )
    }

    @Test
    fun writesUtf8Bom() {

        val result = CsvExporter.create(
            headers = listOf("Дата"),
            rows = emptyList()
        )

        assertEquals(0xEF, result[0].toInt() and 0xFF)
        assertEquals(0xBB, result[1].toInt() and 0xFF)
        assertEquals(0xBF, result[2].toInt() and 0xFF)
    }

    @Test
    fun protectsSpreadsheetFormula() {

        val result = CsvExporter.create(
            headers = listOf("Комментарий"),

            rows = listOf(
                listOf("=1+1")
            )
        )

        assertTrue(
            decodeCsv(result).contains(
                "'=1+1"
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncorrectColumnCount() {

        CsvExporter.create(
            headers = listOf(
                "Дата",
                "Стоимость"
            ),

            rows = listOf(
                listOf("2026-11-18")
            )
        )
    }
}
