
package com.example.autolog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.autolog.data.model.Car

@Database(
    entities = [Car::class],
    version = 1,
    exportSchema = false
)
abstract class AutoLogDatabase : RoomDatabase() {

    abstract fun carDao(): CarDao

    companion object {

        @Volatile
        private var INSTANCE: AutoLogDatabase? = null

        fun getDatabase(context: Context): AutoLogDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AutoLogDatabase::class.java,
                    "autolog_database"
                ).build()

                INSTANCE = instance
                instance
            }
        }
    }
}
