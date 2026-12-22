package com.breno2840.iptv.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tvPlaybackDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "tv_playback")

data class TvPlaybackPosition(
    val sourceId: String,
    val entryId: String
)

/**
 * Stores only opaque source/entry identifiers (never stream URLs or credentials).
 * The identifiers are enough to restore the last channel from the encrypted source library.
 */
class TvPlaybackStore(context: Context) {
    private val dataStore = context.applicationContext.tvPlaybackDataStore
    private val sourceKey = stringPreferencesKey("last_source_id")
    private val entryKey = stringPreferencesKey("last_entry_id")
    private val skipOfflineKey = booleanPreferencesKey("skip_offline_on_startup")
    private val accessibilityModeKey = booleanPreferencesKey("accessibility_mode")

    val skipOfflineOnStartup: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[skipOfflineKey] ?: false
    }

    suspend fun setSkipOfflineOnStartup(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[skipOfflineKey] = enabled }
    }

    val accessibilityMode: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[accessibilityModeKey] ?: false
    }

    suspend fun setAccessibilityMode(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[accessibilityModeKey] = enabled }
    }

    val lastPlayed: Flow<TvPlaybackPosition?> = dataStore.data.map { preferences ->
        val sourceId = preferences[sourceKey]
        val entryId = preferences[entryKey]
        if (sourceId.isNullOrBlank() || entryId.isNullOrBlank()) null
        else TvPlaybackPosition(sourceId, entryId)
    }

    suspend fun save(sourceId: String, entryId: String) {
        dataStore.edit { preferences ->
            preferences[sourceKey] = sourceId
            preferences[entryKey] = entryId
        }
    }

    suspend fun clear() {
        dataStore.edit { preferences ->
            preferences.remove(sourceKey)
            preferences.remove(entryKey)
        }
    }
}
