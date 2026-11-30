package com.joaquimcolacilli.atril.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theViewStartsEmptyAndKeepsWhatWasSaved() =
        runBlocking {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val store =
                    SettingsStore(
                        PreferenceDataStoreFactory.create(
                            scope = scope,
                        ) { File(folder.root, "settings.preferences_pb") },
                    )
                assertNull(store.settings.first().viewPanel)

                store.setView(panel = "screen", size = "large")

                val settings = store.settings.first()
                assertEquals("screen", settings.viewPanel)
                assertEquals("large", settings.viewSize)
            } finally {
                scope.cancel()
            }
        }
}
