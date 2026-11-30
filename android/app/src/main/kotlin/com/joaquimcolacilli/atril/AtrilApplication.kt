package com.joaquimcolacilli.atril

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.joaquimcolacilli.atril.core.data.NetworkClients
import com.joaquimcolacilli.atril.core.data.di.DataModule
import com.joaquimcolacilli.atril.feature.connect.prefetchQrScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import okio.Path.Companion.toOkioPath
import javax.inject.Inject
import javax.inject.Named

@HiltAndroidApp
class AtrilApplication :
    Application(),
    SingletonImageLoader.Factory {
    @Inject
    lateinit var clients: NetworkClients

    override fun onCreate() {
        CrashLog.of(this).install()
        super.onCreate()
        runCatching { prefetchQrScanner(this) }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { clients.images })) }
            .diskCache {
                DiskCache
                    .Builder()
                    .directory(context.cacheDir.resolve(SLIDE_CACHE).toOkioPath())
                    .maxSizeBytes(SLIDE_CACHE_BYTES)
                    .build()
            }.build()

    private companion object {
        const val SLIDE_CACHE = "slides"
        const val SLIDE_CACHE_BYTES = 256L * 1024 * 1024
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Named(DataModule.APP_VERSION)
    fun appVersion(): String = BuildConfig.VERSION_NAME
}
