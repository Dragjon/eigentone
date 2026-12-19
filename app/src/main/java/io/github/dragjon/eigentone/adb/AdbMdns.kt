package io.github.dragjon.eigentone.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Finds the ports wireless debugging is using on this phone. They change each time it's turned on, and Android
 * only announces them on the local network, so this listens for the announcements and keeps this phone's own.
 */
object AdbMdns {
    const val PAIRING = "_adb-tls-pairing._tcp"
    const val CONNECT = "_adb-tls-connect._tcp"
    private const val TAG = "EigentoneAdb"

    /** This phone's port for [type], as it's announced, or null while there's none. */
    @Suppress("DEPRECATION")
    fun ports(context: Context, type: String): Flow<Int?> = callbackFlow {
        val nsd = context.getSystemService(NsdManager::class.java)
        // Resolving one service at a time, as older versions refuse a second one meanwhile.
        val queue = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val found = mutableMapOf<String, Int>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "Discovery failed: $errorCode")
                close()
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceFound(info: NsdServiceInfo) {
                queue.trySend(info)
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                if (found.remove(info.serviceName) != null) trySend(found.values.lastOrNull())
            }
        }
        nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
        val resolver = launchResolver(nsd, queue) { info ->
            val host = info.host
            if (host != null && isThisPhone(host)) {
                found[info.serviceName] = info.port
                trySend(info.port)
            }
        }
        awaitClose {
            resolver.cancel()
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
    }.distinctUntilChanged()

    @Suppress("DEPRECATION")
    private fun kotlinx.coroutines.channels.ProducerScope<Int?>.launchResolver(
        nsd: NsdManager,
        queue: Channel<NsdServiceInfo>,
        onResolved: (NsdServiceInfo) -> Unit,
    ) = launch {
        for (info in queue) {
            val resolved = kotlinx.coroutines.suspendCancellableCoroutine<NsdServiceInfo?> { continuation ->
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        if (continuation.isActive) continuation.resumeWith(Result.success(null))
                    }
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        if (continuation.isActive) continuation.resumeWith(Result.success(serviceInfo))
                    }
                })
            }
            resolved?.let(onResolved)
        }
    }

    /** Whether an announced address is one of this phone's own, rather than another device on the network. */
    private fun isThisPhone(address: InetAddress): Boolean = runCatching {
        if (address.isLoopbackAddress) return true
        NetworkInterface.getNetworkInterfaces().toList().any { nic ->
            nic.inetAddresses.toList().any { it == address || (it is Inet4Address && it.hostAddress == address.hostAddress) }
        }
    }.getOrDefault(false)
}
