package com.wearfit.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wearfit.app.ui.WearFitApp
import com.wearfit.app.ui.WearFitViewModel
import com.wearfit.app.ui.theme.WearFitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val app = application as WearFitApplication
        val factory = WearFitViewModel.Factory(
            appContext = applicationContext,
            repository = app.repository,
            healthConnectManager = app.healthConnectManager
        )

        setContent {
            WearFitTheme {
                val viewModel: WearFitViewModel = viewModel(factory = factory)
                WearFitApp(viewModel = viewModel)
            }
        }
    }
}
