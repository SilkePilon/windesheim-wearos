package nl.silkepilon.windesheim.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Settings(
    val icalKey: String = "",
    val homeStation: String = "AMF",
    val homeStationName: String = "Amersfoort Centraal",
    val schoolStation: String = "ZL",
    val campusWalkMinutes: Int = 9,
    val homeWalkMinutes: Int = 10,
    val notifyDeparture: Boolean = true,
    val dynamicColor: Boolean = true,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val key = stringPreferencesKey("settings_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        p[key]?.let { runCatching { json.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
    }

    suspend fun update(block: (Settings) -> Settings) {
        context.dataStore.edit { p ->
            val cur = p[key]?.let { runCatching { json.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
            p[key] = json.encodeToString(block(cur))
        }
    }
}
