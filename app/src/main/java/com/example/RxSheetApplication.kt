package com.example

import android.app.Application
import com.example.di.AppContainer

/**
 * Process-scoped Application holding the lazy singleton [AppContainer] and triggering
 * asynchronous IO warmup of the prebuilt v9 database on process launch.
 */
class RxSheetApplication : Application() {

    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppContainer(this)
    }

    override fun onCreate() {
        super.onCreate()
        container.warmUpAsync()
    }
}
