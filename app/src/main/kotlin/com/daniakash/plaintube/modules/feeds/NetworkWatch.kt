package com.daniakash.plaintube.modules.feeds

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first

/** Whether the phone has a working connection, and a way to wait for one. */
data class NetworkWatch(val online: () -> Boolean, val awaitOnline: suspend () -> Unit)

/** A connection that is always there, for tests and previews. */
val AlwaysOnline = NetworkWatch(online = { true }, awaitOnline = {})

/** The system's view: online when the default network is validated as reaching the internet. */
fun networkWatch(context: Context): NetworkWatch {
  val connectivity = context.getSystemService(ConnectivityManager::class.java)
  fun validated(capabilities: NetworkCapabilities?) =
    capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
  fun online() = validated(connectivity.getNetworkCapabilities(connectivity.activeNetwork))
  val changes = callbackFlow {
    val callback =
      object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
          trySend(validated(capabilities))
        }

        override fun onLost(network: Network) {
          trySend(online())
        }
      }
    connectivity.registerDefaultNetworkCallback(callback)
    trySend(online())
    awaitClose { connectivity.unregisterNetworkCallback(callback) }
  }
  return NetworkWatch(online = ::online, awaitOnline = { changes.first { it } })
}
