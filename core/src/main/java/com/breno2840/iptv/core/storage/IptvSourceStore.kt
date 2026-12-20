package com.breno2840.iptv.core.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.breno2840.iptv.core.model.IptvSource
import com.breno2840.iptv.core.model.PlaylistEntry
import com.breno2840.iptv.core.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.iptvSourceDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "iptv_sources")

/** A source and the last successfully loaded playlist associated with it. */
data class SourceSnapshot(
    val source: IptvSource,
    val entries: List<PlaylistEntry>
)

/**
 * Persists M3U sources and their parsed entries in app-private storage.
 *
 * The complete payload is encrypted with an Android Keystore AES-GCM key before
 * it is written to Preferences DataStore. This also protects URL query tokens
 * that some providers include in remote playlist addresses.
 */
class IptvSourceStore(context: Context) {
    private val dataStore = context.applicationContext.iptvSourceDataStore
    private val payloadKey = stringPreferencesKey("encrypted_payload")

    val sources: Flow<List<SourceSnapshot>> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            val encrypted = preferences[payloadKey] ?: return@map emptyList()
            decodeSnapshots(Crypto.decrypt(encrypted))
        }

    suspend fun save(snapshot: SourceSnapshot) {
        dataStore.edit { preferences ->
            val current = preferences[payloadKey]?.let {
                decodeSnapshots(Crypto.decrypt(it))
            }.orEmpty()
            val updated = current.filterNot { it.source.id == snapshot.source.id } + snapshot
            preferences[payloadKey] = Crypto.encrypt(encodeSnapshots(updated))
        }
    }

    suspend fun remove(sourceId: String) {
        dataStore.edit { preferences ->
            val current = preferences[payloadKey]?.let {
                decodeSnapshots(Crypto.decrypt(it))
            }.orEmpty()
            val updated = current.filterNot { it.source.id == sourceId }
            if (updated.isEmpty()) preferences.remove(payloadKey)
            else preferences[payloadKey] = Crypto.encrypt(encodeSnapshots(updated))
        }
    }

    private fun encodeSnapshots(snapshots: List<SourceSnapshot>): String {
        val root = JSONArray()
        snapshots.forEach { snapshot ->
            val source = snapshot.source
            val item = JSONObject()
                .put("id", source.id)
                .put("name", source.name)
                .put("type", source.type.name)
                .put("location", source.location)
                .put("lastUpdated", source.lastUpdatedEpochMillis ?: JSONObject.NULL)
            val entries = JSONArray()
            snapshot.entries.forEach { entry ->
                val attributes = JSONObject()
                entry.attributes.forEach { (key, value) -> attributes.put(key, value) }
                entries.put(
                    JSONObject()
                        .put("id", entry.id)
                        .put("name", entry.name)
                        .put("streamUrl", entry.streamUrl)
                        .put("group", entry.group ?: JSONObject.NULL)
                        .put("logoUrl", entry.logoUrl ?: JSONObject.NULL)
                        .put("tvgId", entry.tvgId ?: JSONObject.NULL)
                        .put("attributes", attributes)
                )
            }
            item.put("entries", entries)
            root.put(item)
        }
        return root.toString()
    }

    private fun decodeSnapshots(payload: String): List<SourceSnapshot> {
        val root = JSONArray(payload)
        return buildList(root.length()) {
            for (index in 0 until root.length()) {
                val item = root.getJSONObject(index)
                val source = IptvSource(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    type = SourceType.valueOf(item.getString("type")),
                    location = item.getString("location"),
                    lastUpdatedEpochMillis = item.optLong("lastUpdated").takeIf {
                        !item.isNull("lastUpdated")
                    }
                )
                val entriesJson = item.optJSONArray("entries") ?: JSONArray()
                val entries = buildList(entriesJson.length()) {
                    for (entryIndex in 0 until entriesJson.length()) {
                        val entry = entriesJson.getJSONObject(entryIndex)
                        val attributesJson = entry.optJSONObject("attributes") ?: JSONObject()
                        val attributes = buildMap {
                            val keys = attributesJson.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                put(key, attributesJson.getString(key))
                            }
                        }
                        add(
                            PlaylistEntry(
                                id = entry.getString("id"),
                                name = entry.getString("name"),
                                streamUrl = entry.getString("streamUrl"),
                                group = entry.optString("group").takeIf {
                                    !entry.isNull("group")
                                },
                                logoUrl = entry.optString("logoUrl").takeIf {
                                    !entry.isNull("logoUrl")
                                },
                                tvgId = entry.optString("tvgId").takeIf {
                                    !entry.isNull("tvgId")
                                },
                                attributes = attributes
                            )
                        )
                    }
                }
                add(SourceSnapshot(source, entries))
            }
        }
    }
}

private object Crypto {
    private const val KEY_ALIAS = "breno2840.iptv.source-store"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_SIZE_BYTES = 12
    private const val TAG_SIZE_BITS = 128

    fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > IV_SIZE_BYTES) { "Dados criptografados inválidos." }
        val iv = combined.copyOfRange(0, IV_SIZE_BYTES)
        val encrypted = combined.copyOfRange(IV_SIZE_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(TAG_SIZE_BITS, iv)
        )
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
