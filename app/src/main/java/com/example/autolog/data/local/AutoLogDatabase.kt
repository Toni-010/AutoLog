
package com.example.autolog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Refueling
import com.example.autolog.data.model.Maintenance
import com.example.autolog.data.model.Reminder

@Database(
    entities = [
        Car::class,
        Refueling::class,
        Maintenance::class,
        Reminder::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AutoLogDatabase : RoomDatabase() {

    // Доступ к автомобилям
    abstract fun carDao(): CarDao

    // Доступ к заправкам
    abstract fun refuelingDao(): RefuelingDao

    abstract fun maintenanceDao(): MaintenanceDao

    abstract fun reminderDao(): ReminderDao

    companion object {

        @Volatile
        private var INSTANCE: AutoLogDatabase? = null

        fun getDatabase(context: Context): AutoLogDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AutoLogDatabase::class.java,
                    "autolog_database"
                )
                    // Сохраняем данные при переходе 2 -> 3
                    .addMigrations(MIGRATION_1_2,MIGRATION_2_3, MIGRATION_3_4,  MIGRATION_4_5, MIGRATION_5_6)
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
