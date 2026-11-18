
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


// Миграция Room: версия 3 -> версия 4
// Добавляем признак полного бака.
val MIGRATION_3_4 = object : Migration(3, 4) {

    override fun migrate(db: SupportSQLiteDatabase) {

        db.execSQL(
            """
            ALTER TABLE `refuelings`
            ADD COLUMN `isFullTank`
            INTEGER NOT NULL DEFAULT 0
            """.trimIndent()
        )
    }
}


// Миграция базы данных с версии 4 на 5.
// Добавляем таблицу технического обслуживания.
val MIGRATION_4_5 = object : Migration(4, 5) {

    override fun migrate(
        db: SupportSQLiteDatabase
    ) {

        // Создаём таблицу обслуживания
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS
            `maintenance_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `carId` INTEGER NOT NULL,
                `date` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `mileage` INTEGER NOT NULL,
                `cost` REAL NOT NULL,
                `serviceName` TEXT NOT NULL,
                `comment` TEXT NOT NULL,

                FOREIGN KEY(`carId`)
                REFERENCES `cars`(`id`)
                ON UPDATE NO ACTION
                ON DELETE CASCADE
            )
            """.trimIndent()
        )

        // Индекс для быстрого поиска работ по машине
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS
            `index_maintenance_records_carId`
            ON `maintenance_records` (`carId`)
            """.trimIndent()
        )
    }
}


// Миграция Room: версия 5 -> версия 6.
// Создаём таблицу напоминаний.
val MIGRATION_5_6 = object : Migration(5, 6) {

    override fun migrate(
        db: SupportSQLiteDatabase
    ) {

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `carId` INTEGER NOT NULL,
                `category` TEXT NOT NULL,
                `message` TEXT NOT NULL,
                `conditionType` TEXT NOT NULL,
                `targetDate` TEXT,
                `targetMileage` INTEGER,
                `repeatType` TEXT NOT NULL,
                `repeatInterval` INTEGER,
                `status` TEXT NOT NULL,
                `notificationSent` INTEGER NOT NULL,
                `snoozedUntilDate` TEXT,

                FOREIGN KEY(`carId`)
                REFERENCES `cars`(`id`)
                ON UPDATE NO ACTION
                ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS
            `index_reminders_carId`
            ON `reminders` (`carId`)
            """.trimIndent()
        )
    }
}
