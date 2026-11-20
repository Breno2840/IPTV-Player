package com.breno.iptv.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.media3.ui.PlayerView
import com.breno.iptv.core.*
import com.breno.iptv.player.PlaybackEngine
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TvActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private val store by lazy { ChannelStore(this) }
    private val prefs by lazy { Preferences(this) }
    private lateinit var engine: PlaybackEngine
    private lateinit var importer: PlaylistImporter
    private lateinit var root: FrameLayout
    private var channels = emptyList<Channel>()
    private var index = -1
    private var panel: View? = null
    private var panelTimeout: Runnable? = null
    private var info: View? = null
    private var infoTimeout: Runnable? = null
    private var clock: View? = null
    private var clockTimeout: Runnable? = null
    private var longPress: Runnable? = null
    private var okDown = false
    private var longTriggered = false
    private var suspended = false
    private var activeDialog = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        root = FrameLayout(this)
        setContentView(root)
        val video = PlayerView(this).apply { useController = false; keepScreenOn = true }
        root.addView(video, FrameLayout.LayoutParams(-1,-1))
        engine = PlaybackEngine(this, video)
        importer = PlaylistImporter(this, store)
        scope.launch { reload() }
    }
    private suspend fun reload() {
        val playlists = withContext(Dispatchers.IO) { store.playlists() }
        if (playlists.isEmpty()) { firstRun(); return }
        val active = prefs.activePlaylist() ?: playlists.first().id.also { prefs.setActive(it) }
        channels = withContext(Dispatchers.IO) { store.channels(active) }
        if (channels.isEmpty()) { firstRun(); return }
        val last = prefs.lastChannel()
        tune(channels.indexOfFirst { it.id == last }.takeIf { it >= 0 } ?: 0)
        showClock()
    }
    private fun tune(position: Int) {
        if (channels.isEmpty()) return
        index = (position + channels.size) % channels.size
        val channel = channels[index]
        engine.tune(channel)
        scope.launch { prefs.setLast(channel.id) }
        showInfo()
    }
    private fun showInfo() {
        infoTimeout?.let(handler::removeCallbacks)
        info?.let(root::removeView)
        if (index < 0) return
        val channel = channels[index]
        val label = TextView(this).apply {
            text = "${channel.number ?: index + 1}  ${channel.name}"
            textSize = 19f
            setTextColor(-1)
            setBackgroundColor(0xBB181320.toInt())
            setPadding(24,14,24,14)
        }
        info = label
        root.addView(label, FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.START).apply { setMargins(20,0,0,32) })
        infoTimeout = Runnable { if (info === label) { root.removeView(label); info = null } }
        handler.postDelayed(infoTimeout!!,3000)
    }
    private fun showClock() {
        clockTimeout?.let(handler::removeCallbacks)
        clock?.let(root::removeView)
        val label = TextView(this).apply {
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            textSize = 22f
            setTextColor(-1)
            setPadding(14,12,14,12)
        }
        clock = label
        root.addView(label, FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.END))
        clockTimeout = Runnable { if (clock === label) { root.removeView(label); clock = null } }
        handler.postDelayed(clockTimeout!!,4000)
    }
    private fun cancelPanelTimer() { panelTimeout?.let(handler::removeCallbacks); panelTimeout = null }
    private fun closePanel() {
        cancelPanelTimer()
        panel?.let(root::removeView)
        panel = null
        suspended = false
    }
    private fun openPanel(view: View) {
        closePanel()
        panel = view
        root.addView(view, FrameLayout.LayoutParams(-1,-1))
        resetPanelTimer()
    }
    private fun resetPanelTimer() {
        cancelPanelTimer()
        val current = panel ?: return
        if (current.tag == "setup" || suspended || activeDialog) return
        val duration = if (current.tag == "channels") 10000L else 60000L
        panelTimeout = Runnable { if (panel === current && !suspended) closePanel() }
        handler.postDelayed(panelTimeout!!, duration)
    }
    private fun menu(tagName: String): LinearLayout = LinearLayout(this).apply {
        tag = tagName
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(0xF2181424.toInt())
        setPadding(30,24,30,24)
        isFocusableInTouchMode = true
    }
    private fun option(title: String, action: () -> Unit) = Button(this).apply {
        text = title
        isAllCaps = false
        textSize = 18f
        setOnClickListener { resetPanelTimer(); action() }
    }
    private fun firstRun() {
        val m = menu("setup")
        m.addView(option("Adicionar URL M3U") { inputUrl() })
        m.addView(option("Entrar com Xtream Codes") { toast("Xtream ainda não implementado") })
        m.addView(option("Importar lista local") { pickLocal() })
        openPanel(m)
        m.getChildAt(0).requestFocus()
    }
    private fun showSettings() {
        val m = menu("settings")
        m.addView(option("Adicionar playlist M3U") { inputUrl() })
        m.addView(option("Importar lista local") { pickLocal() })
        m.addView(option("Selecionar playlist") { selectPlaylist() })
        m.addView(option("Sobre") { toast("IPTV Player 0.1 · Media3") })
        m.addView(option("Voltar ao canal") { closePanel() })
        openPanel(m)
        m.getChildAt(0).requestFocus()
    }
    private fun showChannels() {
        if (channels.isEmpty()) return
        val overlay = FrameLayout(this).apply { tag = "channels"; setBackgroundColor(0x26000000) }
        val list = ListView(this).apply {
            setBackgroundColor(0xEF211A32.toInt())
            adapter = ArrayAdapter(this@TvActivity, android.R.layout.simple_list_item_1, channels.mapIndexed { i,c -> "${if (i == index) "● " else "  "}${c.number ?: i+1}  ${c.name}" })
            setOnItemClickListener { _,_,position,_ -> tune(position); closePanel() }
        }
        overlay.addView(list,FrameLayout.LayoutParams((resources.displayMetrics.widthPixels*.42f).toInt().coerceAtLeast(280),-1,Gravity.START))
        openPanel(overlay)
        list.setSelection(index)
        list.requestFocus()
    }
    private fun inputUrl() {
        suspended = true
        activeDialog = true
        cancelPanelTimer()
        val edit = EditText(this).apply { hint = "https://servidor/lista.m3u"; setSingleLine(true) }
        val dialog = android.app.AlertDialog.Builder(this).setTitle("URL M3U").setView(edit)
            .setNegativeButton("Cancelar",null).setPositiveButton("Importar",null).create()
        dialog.setOnShowListener {
            dialog.getButton(-1).setOnClickListener {
                val value = edit.text.toString().trim()
                if (value.isBlank()) { edit.error = "Informe uma URL"; return@setOnClickListener }
                dialog.getButton(-1).isEnabled = false
                scope.launch {
                    try { importer.importUrl(value); dialog.dismiss(); activateNewest() }
                    catch (e: Exception) { edit.error = e.message ?: "Erro"; dialog.getButton(-1).isEnabled = true }
                }
            }
        }
        dialog.setOnDismissListener { suspended = false; activeDialog = false; resetPanelTimer() }
        dialog.show()
    }
    private fun pickLocal() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }, 120)
    }
    @Deprecated("Activity result bridge")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 120 && resultCode == RESULT_OK && data?.data != null) scope.launch {
            try {
                val uri = data.data!!
                try { contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                importer.importLocal(uri)
                activateNewest()
            } catch (e: Exception) { toast(e.message ?: "Falha na importação") }
        }
    }
    private suspend fun activateNewest() {
        val playlists = withContext(Dispatchers.IO) { store.playlists() }
        val latest = playlists.lastOrNull() ?: return
        prefs.setActive(latest.id)
        closePanel()
        reload()
    }
    private fun selectPlaylist() {
        scope.launch {
            val playlists = withContext(Dispatchers.IO) { store.playlists() }
            suspended = true
            activeDialog = true
            cancelPanelTimer()
            val dialog = android.app.AlertDialog.Builder(this@TvActivity)
                .setTitle("Playlists")
                .setItems(playlists.map { it.name }.toTypedArray()) { _,which ->
                    scope.launch { prefs.setActive(playlists[which].id); closePanel(); reload() }
                }.setNegativeButton("Cancelar",null).create()
            dialog.setOnDismissListener { suspended = false; resetPanelTimer() }
            dialog.show()
        }
    }
    private fun toast(message: String) = Toast.makeText(this,message,Toast.LENGTH_LONG).show()
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        val ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER
        if (ok && panel == null) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (!okDown) {
                    okDown = true
                    longTriggered = false
                    longPress = Runnable { if (okDown && panel == null) { longTriggered = true; showSettings() } }
                    handler.postDelayed(longPress!!,10000)
                }
                return true
            }
            if (event.action == KeyEvent.ACTION_UP) {
                val wasDown = okDown
                okDown = false
                longPress?.let(handler::removeCallbacks)
                if (wasDown && !longTriggered) showInfo()
                longTriggered = false
                return true
            }
        }
        if (ok && event.action == KeyEvent.ACTION_UP && okDown) {
            okDown = false
            longPress?.let(handler::removeCallbacks)
            longTriggered = false
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (panel != null) {
                resetPanelTimer()
                if (key == KeyEvent.KEYCODE_BACK) { closePanel(); return true }
                return super.dispatchKeyEvent(event)
            }
            when (key) {
                KeyEvent.KEYCODE_DPAD_UP -> { if (channels.isNotEmpty()) tune(index+1); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { if (channels.isNotEmpty()) tune(index-1); return true }
                KeyEvent.KEYCODE_DPAD_LEFT -> { showChannels(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }
    @Deprecated("Back navigation")
    override fun onBackPressed() { if (panel != null) closePanel() else super.onBackPressed() }
    override fun onDestroy() {
        longPress?.let(handler::removeCallbacks)
        infoTimeout?.let(handler::removeCallbacks)
        clockTimeout?.let(handler::removeCallbacks)
        cancelPanelTimer()
        scope.cancel()
        engine.release()
        store.close()
        super.onDestroy()
    }
}
