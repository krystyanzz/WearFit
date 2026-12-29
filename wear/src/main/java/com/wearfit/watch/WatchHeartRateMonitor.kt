package com.wearfit.watch

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.data.*
import androidx.health.services.client.getCapabilities
import androidx.health.services.client.unregisterMeasureCallback
import com.wearfit.protocol.wearableCall
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlin.math.roundToInt

class WatchHeartRateMonitor(private val context: Context) {
    val readings = callbackFlow<Int?> {
        if (context.checkSelfPermission(Manifest.permission.BODY_SENSORS) != PackageManager.PERMISSION_GRANTED) {
            close()
            return@callbackFlow
        }
        val client = HealthServices.getClient(context).measureClient
        val type = DataType.HEART_RATE_BPM
        if (type !in client.getCapabilities().supportedDataTypesMeasure) {
            close()
            return@callbackFlow
        }
        val callback = object : MeasureCallback {
            override fun onRegistrationFailed(throwable: Throwable) {
                close(throwable)
            }

            override fun onAvailabilityChanged(dataType: DeltaDataType<*, *>, availability: Availability) {
                if (availability != DataTypeAvailability.AVAILABLE) trySend(null)
            }

            override fun onDataReceived(data: DataPointContainer) {
                val value = data.getData(type).lastOrNull()?.value ?: return
                if (value in 1.0..300.0) trySend(value.roundToInt())
            }
        }
        client.registerMeasureCallback(type, callback)
        try {
            awaitClose()
        } finally {
            withContext(NonCancellable) {
                wearableCall { client.unregisterMeasureCallback(type, callback) }
            }
        }
    }.catch {
        if (it is CancellationException) throw it
        emit(null)
    }
}
