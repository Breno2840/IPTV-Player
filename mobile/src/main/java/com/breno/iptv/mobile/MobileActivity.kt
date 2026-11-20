package com.breno.iptv.mobile

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.media3.ui.PlayerView
import com.breno.iptv.core.*
import com.breno.iptv.player.PlaybackEngine
import kotlinx.coroutines.*

class MobileActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val store by lazy { ChannelStore(this) }
    private val prefs by lazy { Preferences(this) }
    private lateinit var engine: PlaybackEngine
    private lateinit var importer: PlaylistImporter
    private var channels = emptyList<Channel>()
    private lateinit var list: ListView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        importer = PlaylistImporter(this, store)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12,12,12,12) }
        setContentView(root)
        val video = PlayerView(this)
        root.addView(video, LinearLayout.LayoutParams(-1, 0, 2f))
        engine = PlaybackEngine(this, video)
        val toolbar = LinearLayout(this)
        toolbar.addView(Button(this).apply { text = "Importar M3U"; setOnClickListener { inputUrl() } })
        toolbar.addView(Button(this).apply { text = "Arquivo"; setOnClickListener { pickLocal() } })
        root.addView(toolbar)
        val search = EditText(this).apply { hint = "Buscar canais"; setSingleLine(true) }
        root.addView(search)
        list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(-1,0,3f))
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s.toString()) }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        scope.launch { reload() }
    }
    private suspend fun reload() {
        val playlists = withContext(Dispatchers.IO) { store.playlists() }
        if (playlists.isNotEmpty()) {
            val id = prefs.activePlaylist() ?: playlists.first().id
            channels = withContext(Dispatchers.IO) { store.channels(id) }
            render("")
        }
    }
    private fun render(query: String) {
        val visible = channels.filter { it.name.contains(query, true) }
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, visible.map { "${it.number ?: ""}  ${it.name}" })
        list.setOnItemClickListener { _, _, position, _ ->
            engine.tune(visible[position])
            scope.launch { prefs.setLast(visible[position].id) }
        }
    }
    private fun inputUrl() {
        val edit = EditText(this).apply { hint = "URL M3U"; setSingleLine(true) }
        android.app.AlertDialog.Builder(this).setTitle("Importar lista").setView(edit)
            .setNegativeButton("Cancelar",null).setPositiveButton("Importar") { _, _ ->
                scope.launch {
                    try {
                        importer.importUrl(edit.text.toString().trim())
                        val p = withContext(Dispatchers.IO) { store.playlists() }
                        prefs.setActive(p.last().id); reload()
                    } catch (e: Exception) { Toast.makeText(this@MobileActivity, e.message ?: "Erro", Toast.LENGTH_LONG).show() }
                }
            }.show()
    }
    private fun pickLocal() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }, 41)
    }
    @Deprecated("Legacy result bridge")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 41 && resultCode == RESULT_OK && data?.data != null) scope.launch {
            try {
                val uri = data.data!!
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                importer.importLocal(uri)
                val p = withContext(Dispatchers.IO) { store.playlists() }
                prefs.setActive(p.last().id); reload()
            } catch (e: Exception) { Toast.makeText(this@MobileActivity,e.message ?: "Erro",Toast.LENGTH_LONG).show() }
        }
    }
    override fun onDestroy() { scope.cancel(); engine.release(); store.close(); super.onDestroy() }
}
