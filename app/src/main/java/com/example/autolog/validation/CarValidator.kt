
package com.example.autolog.validation

object CarValidator {

    // Стандартный российский номер легкового автомобиля
    // Пример: А123ВС77 или А123ВС777
    private val russianPlateRegex = Regex(
        "^[АВЕКМНОРСТУХ][0-9]{3}[АВЕКМНОРСТУХ]{2}[0-9]{2,3}$"
    )

    // Приводим буквы номера к верхнему регистру
    // и убираем пробелы
    fun normalizePlate(plate: String): String {
        return plate.uppercase()
            .filterNot { it.isWhitespace() }
    }

    // Проверяем номер
    fun isValidRussianPlate(plate: String): Boolean {
        val normalized = normalizePlate(plate)
        return russianPlateRegex.matches(normalized)
    }

    // Проверяем данные автомобиля
    // Пустая строка означает отсутствие ошибок
    fun validate(
        brand: String,
        model: String,
        year: String,
        licensePlate: String,
        mileage: String
    ): String {

        val yearNumber = year.toIntOrNull()
        val mileageNumber = mileage.toIntOrNull()

        return when {
            brand.isBlank() ->
                "Введите марку автомобиля"

            brand.trim().length > 50 ->
                "Марка: максимум 50 символов"

            model.isBlank() ->
                "Введите модель автомобиля"

            model.trim().length > 50 ->
                "Модель: максимум 50 символов"

            yearNumber == null || yearNumber !in 1900..2100 ->
                "Год выпуска должен быть от 1900 до 2100"

            licensePlate.isBlank() ->
                "Введите государственный номер"

            !isValidRussianPlate(licensePlate) ->
                "Некорректный госномер. Пример: А123ВС77"

            mileageNumber == null || mileageNumber < 1 ->
                "Пробег должен быть целым числом не менее 1 км"

            else -> ""
        }
    }
}
