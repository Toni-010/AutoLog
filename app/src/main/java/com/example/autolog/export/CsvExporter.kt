
package com.example.autolog.export

import java.io.OutputStream
import java.nio.charset.StandardCharsets

/**
 * Создание CSV-файлов для AutoLog.
 *
 * Формат:
 * - кодировка UTF-8;
 * - разделитель — запятая;
 * - текстовые поля экранируются;
 * - первая строка содержит заголовки.
 */
object CsvExporter {

    // Символ BOM помогает Excel распознать
    // UTF-8 и корректно показать русский текст.
    private val UTF8_BOM = byteArrayOf(
        0xEF.toByte(),
        0xBB.toByte(),
        0xBF.toByte()
    )

    /**
     * Записывает CSV непосредственно в поток.
     *
     * OutputStream позже будет получен через
     * ContentResolver из системного окна Android.
     */
    fun write(
        outputStream: OutputStream,
        headers: List<String>,
        rows: List<List<String>>
    ) {

        require(headers.isNotEmpty()) {
            "CSV должен содержать заголовки"
        }

        require(rows.all { it.size == headers.size }) {
            "Количество значений должно совпадать " +
                    "с количеством столбцов"
        }

        // Формируем содержимое CSV.
        val csv = buildString {

            // Заголовки.
            appendCsvRow(headers)

            // Данные.
            rows.forEach { row ->
                appendCsvRow(row)
            }
        }

        // Записываем BOM.
        outputStream.write(UTF8_BOM)

        // Записываем текст в UTF-8.
        outputStream.write(
            csv.toByteArray(
                StandardCharsets.UTF_8
            )
        )

        outputStream.flush()
    }

    /**
     * Формирует CSV в памяти.
     *
     * Удобно для модульных тестов.
     */
    fun create(
        headers: List<String>,
        rows: List<List<String>>
    ): ByteArray {

        val output = java.io.ByteArrayOutputStream()

        write(
            outputStream = output,
            headers = headers,
            rows = rows
        )

        return output.toByteArray()
    }

    /**
     * Добавляет строку CSV.
     */
    private fun StringBuilder.appendCsvRow(
        values: List<String>
    ) {

        append(
            values.joinToString(",") { value ->
                escapeCsvField(value)
            }
        )

        // Стандартный перенос строк CSV.
        append("\r\n")
    }

    /**
     * Экранирует значение.
     *
     * Например:
     * Сервис "Авто", Москва
     *
     * превратится в:
     * "Сервис ""Авто"", Москва"
     */
    private fun escapeCsvField(
        value: String
    ): String {

        // Не позволяем текстовым значениям,
        // похожим на формулы, автоматически
        // выполняться в электронных таблицах.
        val safeValue = if (
            value.startsWith("=") ||
            value.startsWith("+") ||
            value.startsWith("@") ||
            (value.startsWith("-") &&
                    value.toDoubleOrNull() == null) ||
            value.startsWith("\t") ||
            value.startsWith("\r") ||
            value.startsWith("\n")
        ) {

            "'" + value

        } else {

            value
        }

        // В CSV кавычка внутри значения
        // записывается двумя кавычками.
        val escaped = safeValue.replace(
            "\"",
            "\"\""
        )

        // Заключаем поле в кавычки,
        // если оно содержит спецсимволы.
        val needsQuotes =
            escaped.contains(",") ||
                    escaped.contains("\"") ||
                    escaped.contains("\n") ||
                    escaped.contains("\r")

        return if (needsQuotes) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
