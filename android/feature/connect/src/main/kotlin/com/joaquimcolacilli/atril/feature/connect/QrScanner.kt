package com.joaquimcolacilli.atril.feature.connect

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

sealed interface QrScan {
    data class Scanned(
        val raw: String?,
    ) : QrScan

    data object Unavailable : QrScan

    data object Cancelled : QrScan
}

private fun scannerOptions(): GmsBarcodeScannerOptions =
    GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()

@Composable
fun rememberQrScanner(onResult: (QrScan) -> Unit): () -> Unit {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onResult)
    return remember(context) {
        {
            GmsBarcodeScanning
                .getClient(context, scannerOptions())
                .startScan()
                .addOnSuccessListener { barcode -> latest(QrScan.Scanned(barcode.rawValue)) }
                .addOnCanceledListener { latest(QrScan.Cancelled) }
                .addOnFailureListener { latest(QrScan.Unavailable) }
        }
    }
}

fun prefetchQrScanner(context: Context) {
    val request =
        ModuleInstallRequest
            .newBuilder()
            .addApi(
                GmsBarcodeScanning.getClient(context, scannerOptions()),
            ).build()
    ModuleInstall.getClient(context).installModules(request)
}
