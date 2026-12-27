package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.StudioContainer
import com.example.core.configureAppCheck
import com.example.ui.navigation.NexaStudioApp
import com.example.ui.theme.NexaOmniTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE any UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val container = StudioContainer(applicationContext)

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { MainViewModel(container) }
                }
            )
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()

            NexaOmniTheme(
                themeMode = settings.themeMode,
                motionPreference = settings.motionPreference
            ) {
                NexaStudioApp(
                    container = container,
                    mainViewModel = mainViewModel
                )
            }
        }
    }
}
