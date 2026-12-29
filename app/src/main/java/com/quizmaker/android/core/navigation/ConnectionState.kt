package com.quizmaker.android.core.navigation

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

internal fun ConnectivityManager.hasInternet(): Boolean =
    getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

internal fun ConnectivityManager.observeInternet() = callbackFlow {
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }

        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    registerDefaultNetworkCallback(callback)
    trySend(hasInternet())
    awaitClose { unregisterNetworkCallback(callback) }
}.distinctUntilChanged()

// A refresh failure is temporary. Supabase retries it and publishes the next status.
internal fun canResolveSession(status: SessionStatus, online: Boolean): Boolean =
    status is SessionStatus.NotAuthenticated || (online && status is SessionStatus.Authenticated)
