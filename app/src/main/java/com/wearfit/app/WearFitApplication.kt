package com.wearfit.app

import android.app.Application
import com.wearfit.app.data.health.HealthConnectManager
import com.wearfit.app.data.local.WearFitDatabase
import com.wearfit.app.data.repository.WorkoutRepository

class WearFitApplication : Application() {
    val database: WearFitDatabase by lazy { WearFitDatabase.getInstance(this) }
    val repository: WorkoutRepository by lazy { WorkoutRepository(this, database.workoutDao()) }
    val healthConnectManager: HealthConnectManager by lazy { HealthConnectManager(this) }
}
