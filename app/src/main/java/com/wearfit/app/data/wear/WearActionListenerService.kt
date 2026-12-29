package com.wearfit.app.data.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.wearfit.protocol.ACTION_PATH
import com.wearfit.protocol.WatchAction
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class WearActionListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == ACTION_PATH) WatchAction.decode(event.data)?.let(bus::tryEmit)
    }

    companion object {
        private val bus = MutableSharedFlow<WatchAction>(extraBufferCapacity = 32)
        val actions = bus.asSharedFlow()
    }
}
