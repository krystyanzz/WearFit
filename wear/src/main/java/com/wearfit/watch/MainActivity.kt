package com.wearfit.watch

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model by viewModels<WatchWorkoutViewModel>()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null &&
            checkSelfPermission(Manifest.permission.BODY_SENSORS) != PackageManager.PERMISSION_GRANTED
        ) permission.launch(Manifest.permission.BODY_SENSORS)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) { model.measure() }
        }
        setContent {
            CompositionLocalProvider(LocalAmbientModeManager provides rememberAmbientModeManager()) {
                val ambient = LocalAmbientModeManager.current?.currentAmbientMode is AmbientMode.Ambient
                val ui by model.ui.collectAsStateWithLifecycle()
                WearFitWatchApp(ui, ambient, model::send)
            }
        }
    }
}
