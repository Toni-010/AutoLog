
package com.example.autolog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.autolog.data.model.Car
import com.example.autolog.data.model.Refueling
import com.example.autolog.data.model.Maintenance

@Database(
    entities = [
        Car::class,
        Refueling::class,
        Maintenance::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AutoLogDatabase : RoomDatabase() {

    // Доступ к автомобилям
    abstract fun carDao(): CarDao

    // Доступ к заправкам
    abstract fun refuelingDao(): RefuelingDao

    abstract fun maintenanceDao(): MaintenanceDao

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
                    .addMigrations(MIGRATION_1_2,MIGRATION_2_3, MIGRATION_3_4,  MIGRATION_4_5)
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
