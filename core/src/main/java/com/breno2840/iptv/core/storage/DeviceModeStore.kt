package com.breno2840.iptv.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.deviceModeDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "device_mode")

/**
 * Stores only the user's explicit request to force the TV interface.
 * false means automatic device detection remains active.
 */
class DeviceModeStore(context: Context) {
    private val dataStore = context.applicationContext.deviceModeDataStore
    private val forceTvModeKey = booleanPreferencesKey("force_tv_mode")

    val forceTvMode: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[forceTvModeKey] ?: false
    }

    suspend fun setForceTvMode(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[forceTvModeKey] = enabled }
    }
}
