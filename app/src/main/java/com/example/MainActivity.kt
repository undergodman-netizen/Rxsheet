package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.UserPreferences
import com.example.ui.RxSheetApp
import com.example.ui.platform.configureAppCheck
import com.example.ui.theme.RxSheetTheme
import com.example.ui.theme.toRxThemeMode

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val appContainer = (application as RxSheetApplication).container

        setContent {
            val prefs = appContainer.userPreferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
                .value

            RxSheetTheme(themeMode = prefs.themeMode.toRxThemeMode()) {
                RxSheetApp(container = appContainer)
            }
        }
    }
}
