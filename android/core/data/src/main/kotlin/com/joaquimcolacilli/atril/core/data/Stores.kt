package com.joaquimcolacilli.atril.core.data

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.joaquimcolacilli.atril.core.model.AtrilJson
import com.joaquimcolacilli.atril.core.model.DeviceInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

class DataStoreHostStore(
    private val dataStore: DataStore<Preferences>,
) : HostStore {
    override val host: Flow<PairedHost?> =
        dataStore.data.distinctMap { preferences ->
            preferences[HOST]?.let {
                runCatching {
                    AtrilJson.decodeFromString(
                        PairedHost.serializer(),
                        it,
                    )
                }.getOrNull()
            }
        }

    override suspend fun save(host: PairedHost) {
        dataStore.edit { it[HOST] = AtrilJson.encodeToString(PairedHost.serializer(), host) }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(HOST) }
    }

    private companion object {
        val HOST = stringPreferencesKey("paired_host")
    }
}

data class LiveSettings(
    val notesSizeSp: Int?,
    val showNext: Boolean,
    val showNotes: Boolean,
    val viewPanel: String? = null,
    val viewSize: String? = null,
)

class SettingsStore(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<LiveSettings> =
        dataStore.data.distinctMap { preferences ->
            LiveSettings(
                preferences[NOTES_SIZE],
                preferences[SHOW_NEXT] ?: true,
                preferences[SHOW_NOTES] ?: true,
                preferences[VIEW_PANEL],
                preferences[VIEW_SIZE],
            )
        }

    suspend fun setNotesSize(sp: Int) {
        dataStore.edit { it[NOTES_SIZE] = sp }
    }

    suspend fun setShowNext(show: Boolean) {
        dataStore.edit { it[SHOW_NEXT] = show }
    }

    suspend fun setShowNotes(show: Boolean) {
        dataStore.edit { it[SHOW_NOTES] = show }
    }

    suspend fun setView(
        panel: String,
        size: String,
    ) {
        dataStore.edit {
            it[VIEW_PANEL] = panel
            it[VIEW_SIZE] = size
        }
    }

    private companion object {
        val NOTES_SIZE = intPreferencesKey("notes_size_sp")
        val SHOW_NEXT = booleanPreferencesKey("show_next")
        val SHOW_NOTES = booleanPreferencesKey("show_notes")
        val VIEW_PANEL = stringPreferencesKey("view_panel")
        val VIEW_SIZE = stringPreferencesKey("view_size")
    }
}

private fun <T> Flow<Preferences>.distinctMap(transform: (Preferences) -> T): Flow<T> =
    map(transform).distinctUntilChanged()

class DeviceIdentity(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
    private val appVersion: String,
) {
    suspend fun device(): DeviceInfo {
        val stored = dataStore.data.first()[DEVICE_ID]
        val id = stored ?: UUID.randomUUID().toString().also { created -> dataStore.edit { it[DEVICE_ID] = created } }
        return DeviceInfo(id, name(), PLATFORM, appVersion)
    }

    private fun name(): String {
        val configured =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            } else {
                null
            }
        val name = configured?.takeIf { it.isNotBlank() } ?: Build.MODEL?.takeIf { it.isNotBlank() } ?: FALLBACK_NAME
        return name.trim().take(MAX_NAME)
    }

    private companion object {
        val DEVICE_ID = stringPreferencesKey("device_id")
        const val PLATFORM = "android"
        const val FALLBACK_NAME = "Android"
        const val MAX_NAME = 63
    }
}
