package com.joaquimcolacilli.atril.core.data.di

import android.content.Context
import android.net.Network
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.joaquimcolacilli.atril.core.data.DataStoreHostStore
import com.joaquimcolacilli.atril.core.data.DeviceIdentity
import com.joaquimcolacilli.atril.core.data.HostStore
import com.joaquimcolacilli.atril.core.data.NetworkClients
import com.joaquimcolacilli.atril.core.data.NetworkHostGateway
import com.joaquimcolacilli.atril.core.data.NetworkPairingGateway
import com.joaquimcolacilli.atril.core.data.PairingRepository
import com.joaquimcolacilli.atril.core.data.SessionRepository
import com.joaquimcolacilli.atril.core.data.SettingsStore
import com.joaquimcolacilli.atril.core.discovery.HostDiscovery
import com.joaquimcolacilli.atril.core.network.WifiNetworkMonitor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Named
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun dataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }) {
            context.preferencesDataStoreFile("atril")
        }

    @Provides
    @Singleton
    fun wifiNetworkMonitor(
        @ApplicationContext context: Context,
    ): WifiNetworkMonitor = WifiNetworkMonitor(context)

    @Provides
    @Singleton
    fun networkClients(
        monitor: WifiNetworkMonitor,
        @ApplicationScope scope: CoroutineScope,
    ): NetworkClients = NetworkClients(monitor, scope)

    @Provides
    @Singleton
    fun hostStore(dataStore: DataStore<Preferences>): HostStore = DataStoreHostStore(dataStore)

    @Provides
    @Singleton
    fun hostDiscovery(
        @ApplicationContext context: Context,
    ): HostDiscovery = HostDiscovery(context)

    @Provides
    @Singleton
    fun settingsStore(dataStore: DataStore<Preferences>): SettingsStore = SettingsStore(dataStore)

    @Provides
    @Singleton
    fun deviceIdentity(
        @ApplicationContext context: Context,
        dataStore: DataStore<Preferences>,
        @Named(APP_VERSION) version: String,
    ): DeviceIdentity = DeviceIdentity(context, dataStore, version)

    @Provides
    @Singleton
    fun sessionRepository(
        hosts: HostStore,
        monitor: WifiNetworkMonitor,
        clients: NetworkClients,
        @ApplicationScope scope: CoroutineScope,
    ): SessionRepository =
        SessionRepository(
            hosts = hosts,
            networks = monitor.network,
            gateways = { network -> NetworkHostGateway(clients.forNetwork(network as Network?)) },
            monotonicMillis = SystemClock::elapsedRealtime,
            wallMillis = System::currentTimeMillis,
            scope = scope,
        )

    @Provides
    @Singleton
    fun pairingRepository(
        hosts: HostStore,
        identity: DeviceIdentity,
        clients: NetworkClients,
    ): PairingRepository = PairingRepository(hosts, identity::device) { NetworkPairingGateway(clients.current.value) }

    const val APP_VERSION = "appVersion"
}
