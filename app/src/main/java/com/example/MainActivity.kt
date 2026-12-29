package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.di.AppContainer
import com.example.ui.MainViewModel
import com.example.ui.YanApp
import com.example.ui.theme.YanHH3DTheme

class MainActivity : ComponentActivity() {
    private val container by lazy { AppContainer(applicationContext) }

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            settingsRepository = container.settingsRepository,
            libraryRepository = container.libraryRepository,
            scraperRepository = container.scraperRepository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YanHH3DTheme {
                YanApp(viewModel = mainViewModel)
            }
        }
    }
}
