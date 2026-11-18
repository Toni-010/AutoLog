
package com.example.autolog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import com.example.autolog.domain.statistics.ConsumptionPoint
import com.example.autolog.domain.statistics.MonthlyExpenses

// Vico 2.3.6 — Compose.
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart

import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine

import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart

import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent

// Vico 2.3.6 — Core.
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis

import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer

import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.example.autolog.data.model.Car

// =====================================================
// ФИРМЕННЫЕ ЦВЕТА AUTOLOG
// =====================================================

// Топливо — оранжевый.
private val ChartFuelOrange = Color(0xFFFF922B)

// Техническое обслуживание — жёлтый.
private val ChartMaintenanceYellow = Color(0xFFF5C451)

// Дополнительные цвета для других машин.
private val ChartBlue = Color(0xFF58BBD6)
private val ChartGreen = Color(0xFF70C6A3)
private val ChartPurple = Color(0xFFB59BEE)
private val ChartPink = Color(0xFFE889B5)

// Цвета линий разных автомобилей.
private val CarLineColors = listOf(
    ChartFuelOrange,
    ChartMaintenanceYellow,
    ChartBlue,
    ChartGreen,
    ChartPurple,
    ChartPink
)

// =====================================================
// 1. СТОЛБЧАТЫЙ ГРАФИК РАСХОДОВ ПО МЕСЯЦАМ
// =====================================================

@Composable
fun StatisticsExpensesChart(
    months: List<MonthlyExpenses>,
    modifier: Modifier = Modifier
) {

    // -----------------------------------------
    // Проверяем наличие расходов
    // -----------------------------------------

    val hasExpenses = months.any {
        it.totalExpenses > 0.0
    }

    if (!hasExpenses) {

        Text(
            text = "Нет данных для графика расходов.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        return
    }

    // -----------------------------------------
    // Создаём модель данных Vico
    // -----------------------------------------

    val modelProducer = remember {
        CartesianChartModelProducer()
    }

    // Месяцы обозначаем числами:
    // 0, 1, 2, 3...
    val xValues = remember(months) {
        months.indices.toList()
    }

    // Расходы на топливо.
    val fuelValues = remember(months) {
        months.map {
            it.fuelExpenses.coerceAtLeast(0.0)
        }
    }

    // Расходы на ТО и ремонты.
    val maintenanceValues = remember(months) {
        months.map {
            it.maintenanceExpenses.coerceAtLeast(0.0)
        }
    }

    // -----------------------------------------
    // Обновляем данные графика
    // -----------------------------------------

    // Если пользователь выбрал другой
    // автомобиль или период, модель
    // пересчитывается автоматически.
    LaunchedEffect(months) {

        modelProducer.runTransaction {

            columnSeries {

                // Серия №1 — топливо.
                series(
                    x = xValues,
                    y = fuelValues
                )

                // Серия №2 — ТО и ремонты.
                series(
                    x = xValues,
                    y = maintenanceValues
                )
            }
        }
    }

    // -----------------------------------------
    // Задаём цвета столбцов
    // -----------------------------------------

    // Оранжевые столбцы.
    val fuelColumn = rememberLineComponent(
        fill = fill(ChartFuelOrange),
        thickness = 12.dp
    )

    // Жёлтые столбцы.
    val maintenanceColumn = rememberLineComponent(
        fill = fill(ChartMaintenanceYellow),
        thickness = 12.dp
    )

    // Vico связывает цвета со столбцами
    // в том же порядке, что и серии данных.
    val coloredColumnLayer = rememberColumnCartesianLayer(

        columnProvider =
            ColumnCartesianLayer.ColumnProvider.series(
                fuelColumn,
                maintenanceColumn
            ),

        columnCollectionSpacing = 8.dp
    )

    // -----------------------------------------
    // Форматирование названий месяцев
    // -----------------------------------------

    val monthFormatter = remember {
        DateTimeFormatter.ofPattern(
            "MMM",
            Locale.forLanguageTag("ru-RU")
        )
    }

    // -----------------------------------------
    // Отображаем график
    // -----------------------------------------

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text = "Расходы на топливо и обслуживание",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        CartesianChartHost(

            chart = rememberCartesianChart(

                // Наши цветные столбцы.
                coloredColumnLayer,

                // Вертикальная ось:
                // суммы расходов.
                startAxis = VerticalAxis.rememberStart(),

                // Горизонтальная ось:
                // месяцы.
                bottomAxis = HorizontalAxis.rememberBottom(

                    valueFormatter = { _, value, _ ->

                        val index = value.toInt()

                        // ВАЖНО!
                        //
                        // Vico 2.3.6 не разрешает
                        // пустые строки в подписях.
                        //
                        // Поэтому, если месяц
                        // не найден, показываем
                        // номер позиции.
                        months.getOrNull(index)
                            ?.month
                            ?.format(monthFormatter)
                            ?: index.toString()
                    }
                )
            ),

            modelProducer = modelProducer,

            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        )

        // -------------------------------------
        // Легенда графика
        // -------------------------------------

        Row(
            modifier = Modifier.fillMaxWidth(),

            horizontalArrangement =
                Arrangement.Center,

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            ChartLegendItem(
                color = ChartFuelOrange,
                label = "Топливо"
            )

            Spacer(
                modifier = Modifier.width(20.dp)
            )

            ChartLegendItem(
                color = ChartMaintenanceYellow,
                label = "ТО и ремонты"
            )
        }
    }
}

// =====================================================
// 2. ЛИНЕЙНЫЙ ГРАФИК РАСХОДА ТОПЛИВА
// =====================================================

@Composable
fun StatisticsConsumptionChart(
    points: List<ConsumptionPoint>,
    cars: List<Car>,
    modifier: Modifier = Modifier
) {

    // -----------------------------------------
    // Проверяем количество интервалов
    // -----------------------------------------

    // Для отображения динамики требуется
    // минимум два рассчитанных интервала.
    if (points.size < 2) {

        Text(
            text = "Недостаточно данных для построения " +
                    "графика. Нужны минимум два интервала " +
                    "между полными баками.",

            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        return
    }

    // -----------------------------------------
    // Создаём модель Vico
    // -----------------------------------------

    val modelProducer = remember {
        CartesianChartModelProducer()
    }

    // -----------------------------------------
    // Группируем данные по автомобилям
    // -----------------------------------------

    // Важно:
    // если выбраны "Все автомобили",
    // нельзя соединять данные разных машин
    // одной линией.
    val groupedPoints = remember(points) {

        points
            .groupBy {
                it.carId
            }
            .toSortedMap()
            .toList()
            .map { (carId, group) ->

                carId to group.sortedBy {
                    it.date
                }
            }
            .filter { (_, group) ->
                group.isNotEmpty()
            }
    }

    // -----------------------------------------
    // Передаём данные в Vico
    // -----------------------------------------

    LaunchedEffect(groupedPoints) {

        modelProducer.runTransaction {

            lineSeries {

                groupedPoints.forEach { (_, group) ->

                    // Преобразуем дату в число
                    // дней от 01.01.1970.
                    val xValues = group.map {

                        LocalDate.parse(it.date)
                            .toEpochDay()
                    }

                    // Расход в л/100 км.
                    val yValues = group.map {

                        it.consumptionPer100Km
                    }

                    series(
                        x = xValues,
                        y = yValues
                    )
                }
            }
        }
    }

    // -----------------------------------------
    // Настраиваем цветные линии
    // -----------------------------------------

    // Для каждого автомобиля создаём
    // собственную линию.
    //
    // Если машин больше шести, цвета
    // будут использоваться повторно.
    val coloredLines = groupedPoints.mapIndexed {
            index, _ ->

        val color = CarLineColors[
            index % CarLineColors.size
        ]

        LineCartesianLayer.rememberLine(

            fill = LineCartesianLayer.LineFill.single(
                fill(color)
            )
        )
    }

    val coloredLineLayer = rememberLineCartesianLayer(

        lineProvider =
            LineCartesianLayer.LineProvider.series(
                coloredLines
            )
    )

    // -----------------------------------------
    // Форматирование дат
    // -----------------------------------------

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern(
            "dd.MM",
            Locale.forLanguageTag("ru-RU")
        )
    }

    // -----------------------------------------
    // Отображаем график
    // -----------------------------------------

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text = "Изменение расхода топлива",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        CartesianChartHost(

            chart = rememberCartesianChart(

                // Наши цветные линии.
                coloredLineLayer,

                // Вертикальная ось:
                // литры на 100 километров.
                startAxis = VerticalAxis.rememberStart(),

                // Горизонтальная ось:
                // дата окончания интервала.
                bottomAxis = HorizontalAxis.rememberBottom(

                    valueFormatter = { _, value, _ ->

                        try {

                            LocalDate.ofEpochDay(
                                value.toLong()
                            ).format(dateFormatter)

                        } catch (e: Exception) {

                            // ВАЖНО!
                            // Никогда не возвращаем "".
                            //
                            // Это исправление устраняет
                            // обнаруженный ранее вылет.
                            value.toLong().toString()
                        }
                    }
                )
            ),

            modelProducer = modelProducer,

            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        )

        // -------------------------------------
        // Легенда автомобилей
        // -------------------------------------

        Text(
            text = "Автомобили:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Здесь используем ID автомобиля.
        // На следующем этапе при желании
        // можно передать названия машин.
        Column(
            verticalArrangement =
                Arrangement.spacedBy(6.dp)
        ) {


            groupedPoints.forEachIndexed { index, (carId, _) ->

                val color = CarLineColors[
                    index % CarLineColors.size
                ]

                // Находим автомобиль по его ID.
                val car = cars.find {
                    it.id == carId
                }

                // Формируем название для легенды.
                val carName = if (car != null) {

                    "${car.brand} ${car.model}"

                } else {

                    "Автомобиль №$carId"
                }

                ChartLegendItem(
                    color = color,
                    label = carName
                )
            }

        }

        Text(
            text = "По горизонтали — дата, " +
                    "по вертикали — расход в л/100 км.",

            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// =====================================================
// 3. ОБЩИЙ КОМПОНЕНТ ЛЕГЕНДЫ
// =====================================================

@Composable
private fun ChartLegendItem(
    color: Color,
    label: String
) {

    Row(
        verticalAlignment = Alignment.CenterVertically,

        horizontalArrangement =
            Arrangement.spacedBy(6.dp)
    ) {

        // Цветная точка.
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(
                    color = color,
                    shape = CircleShape
                )
        )

        // Название серии.
        Text(
            text = label,

            style = MaterialTheme.typography.labelSmall,

            color =
                MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
