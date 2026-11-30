
package com.example.autolog

import android.app.Application
import android.util.Log

import ru.dgis.sdk.DGis

class AutoLogApplication : Application() {

    lateinit var sdkContext: ru.dgis.sdk.Context
        private set

    override fun onCreate() {
        super.onCreate()

        // Инициализируем SDK 2ГИС один раз
        // при запуске приложения.
        sdkContext = DGis.initialize(this)

        Log.d(
            "AutoLogMaps",
            "SDK 2ГИС инициализирован"
        )
    }
}
