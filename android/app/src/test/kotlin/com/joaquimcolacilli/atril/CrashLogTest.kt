package com.joaquimcolacilli.atril

import android.app.Application
import android.content.ClipboardManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-port")
class CrashLogTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun anUncaughtErrorIsSavedAndPassedOn() {
        val file = File(folder.root, "crash.txt")
        var forwarded: Throwable? = null
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        try {
            CrashLog(file).install { _, error -> forwarded = error }
            Thread.getDefaultUncaughtExceptionHandler()?.uncaughtException(
                Thread.currentThread(),
                IllegalStateException("boom"),
            )
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }

        assertTrue(file.readText().contains("IllegalStateException: boom"))
        assertTrue(forwarded is IllegalStateException)
    }

    @Test
    fun theNextLaunchOffersTheReportAndThenForgetsIt() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val file = File(context.filesDir, "crash.txt")
        file.writeText(REPORT)
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            compose.waitUntilExactlyOneExists(hasText(NOTICE), TIMEOUT_MILLIS)
            compose.onNodeWithText("Copiar informe").performClick()
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
            assertEquals(REPORT, clip?.getItemAt(0)?.text?.toString())

            compose.onNodeWithText("Cerrar").performClick()
            compose.waitUntilDoesNotExist(hasText(NOTICE), TIMEOUT_MILLIS)
            assertFalse(file.exists())
        } finally {
            scenario.close()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000L
        const val NOTICE = "Atril se cerró por un error la última vez."
        const val REPORT = "java.lang.IllegalStateException: boom"
    }
}
