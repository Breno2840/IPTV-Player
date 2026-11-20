package com.breno.iptv.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.breno.iptv.core.*
import com.breno.iptv.player.PlaybackEngine
import kotlinx.coroutines.*

/** Native Views UI. Keeps a single PlaybackEngine instance across compact/fullscreen transitions. */
class MobileActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val store by lazy { ChannelStore(this) }
    private val prefs by lazy { Preferences(this) }
    private lateinit var engine: PlaybackEngine
    private lateinit var importer: PlaylistImporter
    private lateinit var root: LinearLayout
    private lateinit var videoFrame: FrameLayout
    private lateinit var video: PlayerView
    private lateinit var videoTitle: TextView
    private lateinit var search: EditText
    private lateinit var chips: LinearLayout
    private lateinit var list: RecyclerView
    private lateinit var adapter: ChannelAdapter
    private var channels = emptyList<Channel>()
    private var current: Channel? = null
    private var favorites = emptySet<String>()
    private var selectedGroup = "Todos"
    private var fullscreen = false
    private var fullRoot: FrameLayout? = null
    private val bg = Color.rgb(15, 13, 23)
    private val surface = Color.rgb(32, 29, 44)
    private val purple = Color.rgb(174, 146, 255)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun shape(color: Int, radius: Int = 18) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun text(label: String, size: Float = 16f, color: Int = Color.WHITE) = TextView(this).apply {
        text = label; textSize = size; setTextColor(color); gravity = Gravity.CENTER_VERTICAL
    }
    private fun button(label: String, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 15f; setTextColor(purple); gravity = Gravity.CENTER
        background = shape(surface, 14); setPadding(dp(12),dp(10),dp(12),dp(10))
        isClickable = true; isFocusable = true; setOnClickListener { click() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg; window.navigationBarColor = bg
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        importer = PlaylistImporter(this, store)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        setContentView(root)
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18),dp(12),dp(18),dp(12)) }
        header.addView(text("IPTV Player",22f).apply { setTypeface(null,Typeface.BOLD) }, LinearLayout.LayoutParams(0,dp(44),1f))
        header.addView(button("Playlists") { showPlaylists() })
        root.addView(header)
        videoFrame = FrameLayout(this).apply { background = shape(Color.BLACK,16); clipToOutline = true }
        val dm = resources.displayMetrics
        root.addView(videoFrame,LinearLayout.LayoutParams(-1,dm.widthPixels * 9 / 16).apply { setMargins(dp(12),0,dp(12),0) })
        video = PlayerView(this).apply { useController = false; keepScreenOn = true }
        videoFrame.addView(video,FrameLayout.LayoutParams(-1,-1))
        engine = PlaybackEngine(this,video)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18),dp(9),dp(18),dp(9)) }
        videoTitle = text("Selecione um canal",14f)
        controls.addView(videoTitle,LinearLayout.LayoutParams(0,dp(40),1f))
        controls.addView(button("⛶  Expandir") { setFullscreen(true) })
        root.addView(controls)
        search = EditText(this).apply {
            hint = "⌕  Buscar canais"; setHintTextColor(0xFFAAA5B9.toInt()); setTextColor(Color.WHITE)
            textSize = 15f; setSingleLine(true); background = shape(surface)
            setPadding(dp(16),0,dp(16),0)
        }
        root.addView(search,LinearLayout.LayoutParams(-1,dp(52)).apply { setMargins(dp(14),dp(5),dp(14),dp(8)) })
        val chipScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(14),0,dp(14),dp(8)) }
        chipScroll.addView(chips)
        root.addView(chipScroll)
        list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MobileActivity)
            setHasFixedSize(true)
            itemAnimator = null
            clipToPadding = false
            setPadding(dp(10),0,dp(10),dp(12))
        }
        adapter = ChannelAdapter()
        list.adapter = adapter
        root.addView(list,LinearLayout.LayoutParams(-1,0,1f))
        search.addTextChangedListener(object: android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { filterChannels() }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        scope.launch { reload() }
    }
    private suspend fun reload() {
        val playlists = withContext(Dispatchers.IO) { store.playlists() }
        if (playlists.isEmpty()) { renderCategories(); filterChannels(); return }
        val active = prefs.activePlaylist()?.takeIf { id -> playlists.any { it.id == id } } ?: playlists.first().id
        channels = withContext(Dispatchers.IO) { store.channels(active) }
        favorites = withContext(Dispatchers.IO) { store.favorites() }
        selectedGroup = "Todos"
        renderCategories()
        filterChannels()
    }
    private fun renderCategories() {
        chips.removeAllViews()
        val groups = listOf("Todos","Favoritos") + channels.mapNotNull { it.group?.trim()?.takeIf(String::isNotBlank) }.distinct().sorted()
        for (group in groups) {
            val selected = selectedGroup == group
            val chip = text(group,14f,if (selected) bg else Color.WHITE).apply {
                background = shape(if (selected) purple else surface,22)
                gravity = Gravity.CENTER
                setPadding(dp(18),dp(9),dp(18),dp(9))
                setOnClickListener { selectedGroup = group; renderCategories(); filterChannels() }
            }
            chips.addView(chip,LinearLayout.LayoutParams(-2,dp(40)).apply { rightMargin = dp(8) })
        }
    }
    private fun filterChannels() {
        if (!::adapter.isInitialized) return
        val q = if (::search.isInitialized) search.text.toString().trim() else ""
        val result = channels.filter { c ->
            (selectedGroup == "Todos" || (selectedGroup == "Favoritos" && c.id in favorites) || (selectedGroup != "Favoritos" && c.group == selectedGroup)) &&
                c.name.contains(q,true)
        }
        adapter.submit(result)
    }
    private fun tune(channel: Channel) {
        current = channel
        videoTitle.text = channel.name
        engine.tune(channel)
        adapter.notifyDataSetChanged()
        scope.launch { prefs.setLast(channel.id) }
    }
    private fun setFullscreen(enabled: Boolean) {
        if (fullscreen == enabled) return
        fullscreen = enabled
        videoFrame.removeView(video)
        if (enabled) {
            root.visibility = View.GONE
            val frame = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
            fullRoot = frame
            addContentView(frame,android.view.ViewGroup.LayoutParams(-1,-1))
            frame.addView(video,FrameLayout.LayoutParams(-1,-1))
            val exit = button("✕  Fechar") { setFullscreen(false) }
            frame.addView(exit,FrameLayout.LayoutParams(-2,dp(46),Gravity.TOP or Gravity.END).apply { setMargins(0,dp(14),dp(14),0) })
            window.decorView.systemUiVisibility = 5894
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            fullRoot?.removeView(video)
            fullRoot?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
            fullRoot = null
            videoFrame.addView(video,FrameLayout.LayoutParams(-1,-1))
            root.visibility = View.VISIBLE
            window.decorView.systemUiVisibility = 0
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    override fun onBackPressed() { if (fullscreen) setFullscreen(false) else super.onBackPressed() }
    private fun showPlaylists() {
        scope.launch {
            val playlists = withContext(Dispatchers.IO) { store.playlists() }
            val choices = playlists.map { "▶  ${it.name}" } + listOf("＋  Adicionar URL M3U","＋  Importar arquivo local","Xtream Codes (indisponível nesta versão)")
            AlertDialog.Builder(this@MobileActivity).setTitle("Gerenciar playlists")
                .setItems(choices.toTypedArray()) { _, which ->
                    when {
                        which < playlists.size -> AlertDialog.Builder(this@MobileActivity)
                            .setTitle(playlists[which].name)
                            .setItems(arrayOf("Selecionar", "Remover playlist")) { _, action ->
                                if (action == 0) scope.launch { prefs.setActive(playlists[which].id); reload() }
                                else AlertDialog.Builder(this@MobileActivity).setTitle("Remover playlist?")
                                    .setMessage("Os canais desta playlist serão removidos.")
                                    .setNegativeButton("Cancelar",null).setPositiveButton("Remover") { _,_ ->
                                        scope.launch {
                                            withContext(Dispatchers.IO) { store.deletePlaylist(playlists[which].id) }
                                            val remaining = withContext(Dispatchers.IO) { store.playlists() }
                                            if (remaining.isNotEmpty()) prefs.setActive(remaining.first().id)
                                            channels = emptyList(); reload()
                                        }
                                    }.show()
                            }.show()
                        which == playlists.size -> inputUrl()
                        which == playlists.size+1 -> pickLocal()
                        else -> Toast.makeText(this@MobileActivity,"Xtream ainda não implementado",Toast.LENGTH_LONG).show()
                    }
                }.setNegativeButton("Fechar",null).show()
        }
    }
    private fun inputUrl() {
        val edit = EditText(this).apply { hint = "https://servidor/lista.m3u"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Importar M3U").setView(edit)
            .setNegativeButton("Cancelar",null).setPositiveButton("Importar") { _,_ ->
                scope.launch {
                    try {
                        val before = withContext(Dispatchers.IO) { store.playlists().map { it.id }.toSet() }
                        importer.importUrl(edit.text.toString().trim())
                        val created = withContext(Dispatchers.IO) { store.playlists().firstOrNull { it.id !in before } }
                        if (created != null) prefs.setActive(created.id)
                        reload()
                    } catch (e: Exception) { Toast.makeText(this@MobileActivity,e.message ?: "Erro na importação",Toast.LENGTH_LONG).show() }
                }
            }.show()
    }
    private fun pickLocal() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        },41)
    }
    @Deprecated("Legacy result bridge")
    override fun onActivityResult(requestCode: Int,resultCode: Int,data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 41 && resultCode == RESULT_OK && data?.data != null) scope.launch {
            try {
                val uri = data.data!!
                try { contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                val before = withContext(Dispatchers.IO) { store.playlists().map { it.id }.toSet() }
                importer.importLocal(uri)
                val created = withContext(Dispatchers.IO) { store.playlists().firstOrNull { it.id !in before } }
                if (created != null) prefs.setActive(created.id)
                reload()
            } catch (e: Exception) { Toast.makeText(this@MobileActivity,e.message ?: "Erro na importação",Toast.LENGTH_LONG).show() }
        }
    }
    private inner class ChannelAdapter : RecyclerView.Adapter<ChannelAdapter.Holder>() {
        private var visible = emptyList<Channel>()
        inner class Holder(val row: LinearLayout, val number: TextView, val name: TextView, val state: TextView) : RecyclerView.ViewHolder(row)
        override fun onCreateViewHolder(parent: android.view.ViewGroup,viewType: Int): Holder {
            val row = LinearLayout(this@MobileActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16),dp(10),dp(14),dp(10))
                background = shape(surface,16)
            }
            val number = text("",14f,purple).apply { gravity = Gravity.CENTER }
            val name = text("",16f)
            val state = text("",14f,purple)
            row.addView(number,LinearLayout.LayoutParams(dp(54),dp(48)))
            row.addView(name,LinearLayout.LayoutParams(0,dp(48),1f))
            row.addView(state,LinearLayout.LayoutParams(dp(34),dp(48)))
            return Holder(row,number,name,state)
        }
        override fun getItemCount() = visible.size
        override fun onBindViewHolder(holder: Holder,position: Int) {
            val c = visible[position]
            holder.number.text = c.number?.toString() ?: "▣"
            holder.name.text = c.name
            holder.state.text = if (c.id in favorites) "♥" else "♡"
            holder.state.setOnClickListener {
                val favorite = c.id !in favorites
                favorites = if (favorite) favorites + c.id else favorites - c.id
                scope.launch { withContext(Dispatchers.IO) { store.setFavorite(c.id,favorite) } }
                filterChannels()
                notifyDataSetChanged()
            }
            holder.name.setTextColor(if (c.id == current?.id) purple else Color.WHITE)
            holder.row.setOnClickListener { tune(c) }
            holder.row.layoutParams = RecyclerView.LayoutParams(-1,dp(68)).apply { bottomMargin = dp(6) }
        }
        fun submit(next: List<Channel>) {
            val old = visible
            val diff = DiffUtil.calculateDiff(object: DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = next.size
                override fun areItemsTheSame(o: Int,n: Int) = old[o].id == next[n].id
                override fun areContentsTheSame(o: Int,n: Int) = old[o] == next[n]
            })
            visible = next
            diff.dispatchUpdatesTo(this)
        }
    }
    override fun onDestroy() { scope.cancel(); engine.release(); store.close(); super.onDestroy() }
}
