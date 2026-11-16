
package com.example.autolog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material3.MaterialTheme
import com.example.autolog.data.local.AutoLogDatabase
import com.example.autolog.data.repository.CarRepository
import com.example.autolog.ui.screens.CarListScreen
import com.example.autolog.ui.viewmodel.CarViewModel
import com.example.autolog.ui.viewmodel.CarViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Получаем базу данных
        val database = AutoLogDatabase.getDatabase(
            applicationContext
        )

        // Создаём Repository
        val repository = CarRepository(
            database.carDao()
        )

        // Создаём Factory для ViewModel
        val factory = CarViewModelFactory(repository)

        // Показываем экран автомобилей
        setContent {

            MaterialTheme {

                val carViewModel: CarViewModel = viewModel(
                    factory = factory
                )

                CarListScreen(
                    viewModel = carViewModel
                )
            }
        }
    }
}
