
package com.example.autolog.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Переход базы данных с версии 1 на версию 2
val MIGRATION_1_2 = object : Migration(1, 2) {

    override fun migrate(db: SupportSQLiteDatabase) {

        // Создаём таблицу заправок
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `refuelings` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `carId` INTEGER NOT NULL,
                `date` TEXT NOT NULL,
                `liters` REAL NOT NULL,
                `pricePerLiter` REAL NOT NULL,
                `mileage` INTEGER NOT NULL,
                `fuelType` TEXT NOT NULL,
                FOREIGN KEY(`carId`) REFERENCES `cars`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )

        // Создаём индекс по ID автомобиля
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_refuelings_carId`
            ON `refuelings` (`carId`)
            """.trimIndent()
        )
    }
}

// Переход с версии 2 на версию 3
// Закрепляем ограничение:
// одна заправка на одну дату для одного автомобиля.
val MIGRATION_2_3 = object : Migration(2, 3) {

    override fun migrate(db: SupportSQLiteDatabase) {

        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS
            `index_refuelings_carId_date`
            ON `refuelings` (`carId`, `date`)
            """.trimIndent()
        )
    }
}
