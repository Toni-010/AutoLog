
package com.example.autolog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.autolog.data.model.Car
import com.example.autolog.ui.viewmodel.CarViewModel

@Composable
fun CarListScreen(viewModel: CarViewModel) {

    // Получаем список автомобилей из ViewModel
    val cars by viewModel.cars.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Text(
            text = "Мои автомобили",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (cars.isEmpty()) {

            Text(
                text = "Автомобилей пока нет"
            )

        } else {

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                items(
                    items = cars,
                    key = { car -> car.id }
                ) { car ->

                    CarItem(car = car)
                }
            }
        }
    }
}

@Composable
fun CarItem(car: Car) {

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(text = "Год выпуска: ${car.year}")

            Text(text = "Госномер: ${car.licensePlate}")

            Text(text = "Пробег: ${car.mileage} км")

            Text(text = "Топливо: ${car.fuelType}")
        }
    }
}
