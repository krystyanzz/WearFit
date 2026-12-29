package com.wearfit.watch

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.Wearable
import com.wearfit.protocol.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

class WatchDataLayerClient(private val context: Context) {
    private val uri = Uri.parse("wear://*$STATE_PATH")

    // Subscribe before reading the persisted snapshot so startup cannot miss a change.
    val states = callbackFlow {
        val client = Wearable.getDataClient(context)
        val listener = DataClient.OnDataChangedListener { trySend(Unit) }
        try {
            client.addListener(listener, uri, DataClient.FILTER_LITERAL).await()
            trySend(Unit)
            awaitClose()
        } finally {
            wearableCall { client.removeListener(listener) }
        }
    }.conflate().mapNotNull {
        val items = Wearable.getDataClient(context).getDataItems(uri).await()
        try {
            if (items.count == 0) WatchWorkoutState()
            else items[0].data?.let(WatchWorkoutState::decode)
        } finally {
            items.release()
        }
    }.retryWhen { failure, _ ->
        if (failure is CancellationException) throw failure
        kotlinx.coroutines.delay(10_000)
        true
    }

    suspend fun send(message: WatchAction): Boolean = wearableCall {
        val client = Wearable.getMessageClient(context)
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        nodes.map { node ->
            wearableCall { client.sendMessage(node.id, ACTION_PATH, message.encode()).await() }.isSuccess
        }.any { it }
    }.getOrDefault(false)
}
