package com.joaquimcolacilli.atril

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import java.io.File
import java.util.Date

class CrashLog(
    private val file: File,
) {
    fun install(next: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()) {
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file.writeText(report(thread, error)) }
            next?.uncaughtException(thread, error)
        }
    }

    fun read(): String? = runCatching { file.takeIf(File::exists)?.readText() }.getOrNull()

    fun clear() {
        runCatching { file.delete() }
    }

    companion object {
        private const val FILE_NAME = "crash.txt"

        fun of(context: Context): CrashLog = CrashLog(File(context.filesDir, FILE_NAME))

        fun report(
            thread: Thread,
            error: Throwable,
        ): String =
            buildString {
                appendLine(
                    "Atril ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                )
                appendLine("${Build.MANUFACTURER} ${Build.MODEL} · ${Date()}")
                appendLine("Thread: ${thread.name}")
                append(error.stackTraceToString())
            }
    }
}

fun copyReport(
    context: Context,
    report: String,
) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Atril", report))
}

@Composable
fun CrashNotice(
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AtrilTheme.colors
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars).padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .background(colors.surfaceRaised, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                stringResource(R.string.crash_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCopy) { Text(stringResource(R.string.crash_copy), color = colors.brand) }
                TextButton(
                    onClick = onDismiss,
                ) { Text(stringResource(R.string.crash_dismiss), color = colors.textSecondary) }
            }
        }
    }
}
