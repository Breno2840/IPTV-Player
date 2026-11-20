package com.breno.iptv.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.settings by preferencesDataStore(name = "iptv_settings")
class Preferences(private val context: Context) {
    private val active = stringPreferencesKey("active_playlist")
    private val last = stringPreferencesKey("last_channel_id")
    suspend fun activePlaylist(): String? = context.settings.data.first()[active]
    suspend fun lastChannel(): String? = context.settings.data.first()[last]
    suspend fun setActive(id: String) { context.settings.edit { it[active] = id } }
    suspend fun setLast(id: String) { context.settings.edit { it[last] = id } }
}
