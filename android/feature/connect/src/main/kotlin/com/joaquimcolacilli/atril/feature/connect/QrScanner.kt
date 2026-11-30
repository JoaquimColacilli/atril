package com.joaquimcolacilli.atril.feature.connect

import android.app.Activity
import android.content.Context
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface QrScan {
    data class Scanned(
        val raw: String?,
    ) : QrScan

    data object Cancelled : QrScan

    data object Unavailable : QrScan

    data class Failed(
        val error: Throwable,
    ) : QrScan
}

fun interface QrScanner {
    suspend fun scan(): QrScan
}

object QrScanners {
    @Volatile
    var factory: (Activity) -> QrScanner = ::PlayServicesQrScanner
}

class PlayServicesQrScanner(
    private val activity: Activity,
) : QrScanner {
    override suspend fun scan(): QrScan =
        try {
            val client = GmsBarcodeScanning.getClient(activity, scannerOptions())
            if (ready(client)) start(client) else QrScan.Unavailable
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            QrScan.Failed(error)
        }

    private suspend fun ready(client: GmsBarcodeScanner): Boolean {
        val modules = ModuleInstall.getClient(activity)
        val available =
            try {
                modules.areModulesAvailable(client).awaitResult().areModulesAvailable()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                false
            }
        if (!available) {
            runCatching { modules.installModules(ModuleInstallRequest.newBuilder().addApi(client).build()) }
        }
        return available
    }

    private suspend fun start(client: GmsBarcodeScanner): QrScan =
        suspendCancellableCoroutine { continuation ->
            client
                .startScan()
                .addOnSuccessListener { barcode -> continuation.resume(QrScan.Scanned(barcode.rawValue)) }
                .addOnCanceledListener { continuation.resume(QrScan.Cancelled) }
                .addOnFailureListener { error -> continuation.resume(QrScan.Failed(error)) }
        }
}

private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value -> continuation.resume(value) }
        addOnFailureListener { error -> continuation.resumeWithException(error) }
        addOnCanceledListener { continuation.resumeWithException(IllegalStateException("Task was canceled")) }
    }

private fun scannerOptions(): GmsBarcodeScannerOptions =
    GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()

fun prefetchQrScanner(context: Context) {
    val request =
        ModuleInstallRequest
            .newBuilder()
            .addApi(
                GmsBarcodeScanning.getClient(context, scannerOptions()),
            ).build()
    ModuleInstall.getClient(context).installModules(request)
}
