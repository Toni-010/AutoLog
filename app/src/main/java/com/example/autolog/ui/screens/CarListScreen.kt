
package com.example.autolog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.autolog.data.model.Car
import com.example.autolog.ui.viewmodel.CarViewModel

@Composable
fun CarListScreen(viewModel: CarViewModel) {

    // Получаем список автомобилей из Room через ViewModel
    val cars by viewModel.cars.collectAsStateWithLifecycle()

    // Показывать ли форму добавления
    var showAddForm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        // Оранжевая кнопка добавления
        floatingActionButton = {
            if (cars.size < 10) {
                FloatingActionButton(
                    onClick = { showAddForm = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {

            Text(
                text = "Мои автомобили",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (cars.isEmpty()) {

                Text(
                    text = "Автомобилей пока нет. Нажмите +, чтобы добавить.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

            if (cars.size >= 10) {
                Text(
                    text = "Достигнут лимит: 10 автомобилей",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }

    // Открываем форму добавления
    if (showAddForm) {

        CarFormScreen(
            existingCars = cars,

            onSave = { car ->
                viewModel.addCar(car)
                showAddForm = false
            },

            onDismiss = {
                showAddForm = false
            }
        )
    }
}

@Composable
fun CarItem(car: Car) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                text = "${car.brand} ${car.model}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(text = "Год выпуска: ${car.year}")

            Text(text = "Госномер: ${car.licensePlate}")

            Text(text = "Пробег: ${car.mileage} км")

            Text(text = "Топливо: ${car.fuelType}")
        }
    }
}
