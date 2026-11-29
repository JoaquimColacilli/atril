package com.joaquimcolacilli.atril.core.discovery

import android.content.Context
import android.net.nsd.DiscoveryRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.Executor

data class FoundHost(
    val name: String,
    val hostId: String?,
    val address: String,
    val port: Int,
)

class DiscoveryFailure(
    val code: Int,
) : Exception("Service discovery failed with code $code")

class HostDiscovery(
    private val context: Context,
) {
    private val nsd: NsdManager = context.getSystemService(NsdManager::class.java)

    fun hosts(): Flow<List<FoundHost>> =
        callbackFlow {
            val found = LinkedHashMap<String, FoundHost>()
            val publish = { key: String, host: FoundHost? ->
                val snapshot =
                    synchronized(found) {
                        if (host == null) found.remove(key) else found[key] = host
                        found.values.toList()
                    }
                trySend(snapshot)
                Unit
            }
            val resolver: Resolver =
                if (Build.VERSION.SDK_INT >= CALLBACK_API) {
                    CallbackResolver(nsd, ContextCompat.getMainExecutor(context), publish)
                } else {
                    QueueResolver(nsd, publish)
                }
            val lock = if (Build.VERSION.SDK_INT < CALLBACK_API) multicastLock() else null
            val listener =
                listener(
                    onFound = resolver::resolve,
                    onLost = { info ->
                        resolver.forget(info)
                        publish(info.serviceName, null)
                    },
                    onFailed = { code -> close(DiscoveryFailure(code)) },
                )
            trySend(emptyList())
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            awaitClose {
                runCatching { nsd.stopServiceDiscovery(listener) }
                resolver.close()
                lock?.release()
            }
        }

    @RequiresApi(PICKER_API)
    fun pick(): Flow<FoundHost> =
        callbackFlow {
            val executor = ContextCompat.getMainExecutor(context)
            var callback: NsdManager.ServiceInfoCallback? = null
            val listener =
                listener(
                    onFound = { info ->
                        if (callback == null) {
                            val resolved =
                                serviceInfoCallback { updated ->
                                    updated?.let { found(it, it.hostAddresses) }?.let { host ->
                                        trySend(host)
                                        close()
                                    }
                                }
                            callback = resolved
                            nsd.registerServiceInfoCallback(info, executor, resolved)
                        }
                    },
                    onLost = {},
                    onFailed = { code -> close(DiscoveryFailure(code)) },
                )
            val request = DiscoveryRequest.Builder(SERVICE_TYPE).setFlags(DiscoveryRequest.FLAG_SHOW_PICKER).build()
            nsd.discoverServices(request, executor, listener)
            awaitClose {
                runCatching { nsd.stopServiceDiscovery(listener) }
                callback?.let { runCatching { nsd.unregisterServiceInfoCallback(it) } }
            }
        }

    private fun multicastLock(): WifiManager.MulticastLock? =
        context.applicationContext
            .getSystemService(WifiManager::class.java)
            ?.createMulticastLock(LOCK_TAG)
            ?.apply {
                setReferenceCounted(false)
                acquire()
            }

    private interface Resolver {
        fun resolve(info: NsdServiceInfo)

        fun forget(info: NsdServiceInfo)

        fun close()
    }

    @RequiresApi(CALLBACK_API)
    private inner class CallbackResolver(
        private val nsd: NsdManager,
        private val executor: Executor,
        private val publish: (String, FoundHost?) -> Unit,
    ) : Resolver {
        private val callbacks = mutableMapOf<String, NsdManager.ServiceInfoCallback>()

        override fun resolve(info: NsdServiceInfo) {
            val key = info.serviceName
            synchronized(callbacks) {
                if (callbacks.containsKey(key)) return
                val callback =
                    serviceInfoCallback { updated ->
                        publish(key, updated?.let { found(it, it.hostAddresses) })
                    }
                callbacks[key] = callback
                nsd.registerServiceInfoCallback(info, executor, callback)
            }
        }

        override fun forget(info: NsdServiceInfo) {
            synchronized(callbacks) {
                callbacks.remove(info.serviceName)
            }?.let { runCatching { nsd.unregisterServiceInfoCallback(it) } }
        }

        override fun close() {
            val all = synchronized(callbacks) { callbacks.values.toList().also { callbacks.clear() } }
            all.forEach { runCatching { nsd.unregisterServiceInfoCallback(it) } }
        }
    }

    private class QueueResolver(
        private val nsd: NsdManager,
        private val publish: (String, FoundHost?) -> Unit,
    ) : Resolver {
        private val queue = ArrayDeque<NsdServiceInfo>()
        private var busy = false
        private var closed = false

        override fun resolve(info: NsdServiceInfo) {
            synchronized(this) { queue.addLast(info) }
            next()
        }

        override fun forget(info: NsdServiceInfo) {
            synchronized(this) { queue.removeAll { it.serviceName == info.serviceName } }
        }

        override fun close() {
            synchronized(this) {
                closed = true
                queue.clear()
            }
        }

        @Suppress("DEPRECATION")
        private fun next() {
            val info =
                synchronized(this) {
                    if (busy || closed) return
                    queue.removeFirstOrNull()?.also { busy = true }
                } ?: return
            nsd.resolveService(
                info,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(
                        serviceInfo: NsdServiceInfo,
                        errorCode: Int,
                    ) {
                        done()
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        publish(serviceInfo.serviceName, found(serviceInfo, listOfNotNull(serviceInfo.host)))
                        done()
                    }
                },
            )
        }

        private fun done() {
            synchronized(this) { busy = false }
            next()
        }
    }

    companion object {
        const val SERVICE_TYPE = "_atril._tcp"
        private const val CALLBACK_API = 34
        private const val PICKER_API = 37
        private const val LOCK_TAG = "atril-discovery"
        private const val ID_ATTRIBUTE = "id"

        private fun found(
            info: NsdServiceInfo,
            addresses: List<InetAddress>,
        ): FoundHost? {
            val ipv4 = addresses.filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress ?: return null
            val id = info.attributes[ID_ATTRIBUTE]?.toString(Charsets.UTF_8)
            return FoundHost(info.serviceName, id, ipv4, info.port)
        }

        private fun listener(
            onFound: (NsdServiceInfo) -> Unit,
            onLost: (NsdServiceInfo) -> Unit,
            onFailed: (Int) -> Unit,
        ): NsdManager.DiscoveryListener =
            object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) = Unit

                override fun onDiscoveryStopped(serviceType: String) = Unit

                override fun onStartDiscoveryFailed(
                    serviceType: String,
                    errorCode: Int,
                ) = onFailed(errorCode)

                override fun onStopDiscoveryFailed(
                    serviceType: String,
                    errorCode: Int,
                ) = Unit

                override fun onServiceFound(serviceInfo: NsdServiceInfo) = onFound(serviceInfo)

                override fun onServiceLost(serviceInfo: NsdServiceInfo) = onLost(serviceInfo)
            }

        @RequiresApi(CALLBACK_API)
        private fun serviceInfoCallback(onUpdate: (NsdServiceInfo?) -> Unit): NsdManager.ServiceInfoCallback =
            object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit

                override fun onServiceUpdated(serviceInfo: NsdServiceInfo) = onUpdate(serviceInfo)

                override fun onServiceLost() = onUpdate(null)

                override fun onServiceInfoCallbackUnregistered() = Unit
            }
    }
}
