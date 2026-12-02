package com.breno.iptv.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.color.DynamicColors
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.content.pm.ActivityInfo
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.media3.ui.PlayerView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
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
    private lateinit var compactOverlay: LinearLayout
    private lateinit var compactExpand: View
    private var originalOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var originalUiFlags = 0
    private var compactHide: Runnable? = null
    private lateinit var search: EditText
    private lateinit var chips: LinearLayout
    private lateinit var list: RecyclerView
    private lateinit var adapter: ChannelAdapter
    private var channels = emptyList<Channel>()
    private var current: Channel? = null
    private var favorites = emptySet<String>()
    private var selectedGroup = "Todos"
    private var fullscreen = false
    private var overlayPage: View? = null
    private var emptyMessage: TextView? = null
    private var busy = false
    private var fullRoot: FrameLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private var hideControls: Runnable? = null
    private var fullscreenExit: View? = null
    private data class AppPalette(val name: String, val bg: Int, val surface: Int, val accent: Int, val text: Int, val muted: Int)
    private val palettes = listOf(
        AppPalette("Violeta", Color.rgb(15,13,23), Color.rgb(32,29,44), Color.rgb(255,202,112), Color.WHITE, 0xFFBEB8CD.toInt()),
        AppPalette("Oceano", Color.rgb(8,17,29), Color.rgb(22,37,55), Color.rgb(92,190,255), Color.WHITE, 0xFFB4C8DA.toInt()),
        AppPalette("Esmeralda", Color.rgb(9,20,18), Color.rgb(25,43,38), Color.rgb(105,218,169), Color.WHITE, 0xFFB5CEC3.toInt()),
        AppPalette("Âmbar", Color.rgb(25,16,10), Color.rgb(48,34,24), Color.rgb(255,183,91), Color.WHITE, 0xFFD8C1A8.toInt()),
        AppPalette("Rosa", Color.rgb(25,12,22), Color.rgb(47,27,43), Color.rgb(255,143,190), Color.WHITE, 0xFFD9B9CC.toInt())
    )
    private var paletteIndex = 0
    private val palette get() = palettes[paletteIndex.coerceIn(palettes.indices)]
    private val bg get() = palette.bg
    private val surface get() = palette.surface
    private val purple get() = palette.accent
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha shl 24)

    private fun blendColor(base: Int, overlay: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val r = (Color.red(base) * (1f - f) + Color.red(overlay) * f).toInt()
        val g = (Color.green(base) * (1f - f) + Color.green(overlay) * f).toInt()
        val b = (Color.blue(base) * (1f - f) + Color.blue(overlay) * f).toInt()
        return Color.rgb(r, g, b)
    }
    private fun shape(color: Int, radius: Int = 18) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun text(label: String, size: Float = 16f, color: Int = Color.WHITE) = TextView(this).apply {
        text = label; textSize = size; setTextColor(if (color == Color.WHITE) palette.text else color); gravity = Gravity.CENTER_VERTICAL
    }
    private fun button(label: String, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 15f; setTextColor(purple); gravity = Gravity.CENTER
        background = shape(surface, 14); setPadding(dp(12),dp(10),dp(12),dp(10))
        isClickable = true; isFocusable = true; setOnClickListener { click() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw the app background edge-to-edge, but keep interactive content inside system-bar insets.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        paletteIndex = getSharedPreferences("mobile_ui", MODE_PRIVATE).getInt("theme_index", 0).coerceIn(palettes.indices)
        importer = PlaylistImporter(this, store)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safeInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom)
            insets
        }
        setContentView(root)
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14),dp(6),dp(14),dp(6)) }
        header.addView(text("IPTV Player",20f).apply { setTypeface(null,Typeface.BOLD) }, LinearLayout.LayoutParams(0,dp(42),1f))
        header.addView(button("⚙") { showSettingsPage() }.apply { contentDescription = "Configurações"; minWidth = dp(48); minHeight = dp(44) })
        root.addView(header)
        videoFrame = FrameLayout(this).apply { background = shape(Color.BLACK,16); clipToOutline = true }
        root.addView(videoFrame,LinearLayout.LayoutParams(-1,((resources.displayMetrics.widthPixels - dp(20)) * 9 / 16)).apply { setMargins(dp(10),0,dp(10),0) })
        videoFrame.addOnLayoutChangeListener { view, left, top, right, bottom, _, _, _, _ ->
            if (!fullscreen) {
                val width = right - left
                val desired = width * 9 / 16
                if (width > 0 && bottom - top != desired) view.layoutParams = view.layoutParams.apply { height = desired }
            }
        }
        video = PlayerView(this).apply {
            useController = false
            keepScreenOn = getSharedPreferences("mobile_ui", MODE_PRIVATE).getBoolean("keep_screen_on", true)
        }
        videoFrame.addView(video,FrameLayout.LayoutParams(-1,-1))
        engine = PlaybackEngine(this,video)
        compactOverlay = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12),dp(5),dp(10),dp(5)); setBackgroundColor(0x99000000.toInt()) }
        compactExpand = button("⛶") { setFullscreen(true) }.apply { contentDescription = "Abrir vídeo em tela cheia"; minWidth = dp(48); minHeight = dp(44) }
        compactOverlay.addView(text("IPTV Player",13f), LinearLayout.LayoutParams(0,dp(44),1f))
        compactOverlay.addView(compactExpand)
        videoFrame.addView(compactOverlay,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        videoFrame.setOnClickListener { showCompactControls() }
        showCompactControls()
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14),dp(2),dp(14),dp(2)) }
        videoTitle = text("Selecione um canal",14f)
        controls.addView(videoTitle,LinearLayout.LayoutParams(-1,dp(30)))
        root.addView(controls)
        search = EditText(this).apply {
            hint = "⌕  Buscar canais"; setHintTextColor(palette.muted); setTextColor(palette.text)
            textSize = 15f; setSingleLine(true); background = shape(surface)
            setPadding(dp(16),0,dp(16),0)
        }
        root.addView(search,LinearLayout.LayoutParams(-1,dp(46)).apply { setMargins(dp(12),dp(4),dp(12),dp(6)) })
        val chipScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12),0,dp(12),dp(5)) }
        chipScroll.addView(chips)
        root.addView(chipScroll)
        list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MobileActivity)
            setHasFixedSize(true)
            itemAnimator = null
            clipToPadding = false
            setPadding(dp(8),0,dp(8),dp(20))
        }
        adapter = ChannelAdapter()
        list.adapter = adapter
        val listContainer = FrameLayout(this)
        listContainer.addView(list,FrameLayout.LayoutParams(-1,-1))
        emptyMessage = text("Adicione uma playlist para começar",15f,palette.muted).apply { gravity = Gravity.CENTER; visibility = View.GONE; setPadding(dp(24),dp(12),dp(24),dp(12)) }
        listContainer.addView(emptyMessage,FrameLayout.LayoutParams(-1,-1))
        root.addView(listContainer,LinearLayout.LayoutParams(-1,0,1f))
        search.addTextChangedListener(object: android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { filterChannels() }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        scope.launch { reload() }
    }
    private suspend fun reload() {
        val playlists = withContext(Dispatchers.IO) { store.playlists() }
        if (playlists.isEmpty()) { channels = emptyList(); renderCategories(); filterChannels(); return }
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
            val chip = text(group,14f,if (selected) bg else palette.text).apply {
                background = shape(if (selected) purple else surface,22)
                gravity = Gravity.CENTER
                setPadding(dp(18),dp(9),dp(18),dp(9))
                setOnClickListener { selectedGroup = group; renderCategories(); filterChannels() }
            }
            chips.addView(chip,LinearLayout.LayoutParams(-2,dp(34)).apply { rightMargin = dp(6) })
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
        emptyMessage?.apply { text = when { channels.isEmpty() -> "Nenhum canal disponível. Adicione ou atualize uma playlist."; result.isEmpty() -> "Nenhum canal encontrado para esta busca."; else -> "" }; visibility = if (result.isEmpty()) View.VISIBLE else View.GONE }
    }
    private fun tune(channel: Channel) {
        current = channel
        videoTitle.text = channel.name
        if (::compactOverlay.isInitialized) (compactOverlay.getChildAt(0) as? TextView)?.text = channel.name
        showCompactControls()
        engine.tune(channel)
        adapter.notifyDataSetChanged()
        scope.launch { prefs.setLast(channel.id) }
    }
    private fun showCompactControls() {
        if (fullscreen || !::compactOverlay.isInitialized) return
        compactOverlay.visibility = View.VISIBLE
        compactHide?.let(handler::removeCallbacks)
        compactHide = Runnable { if (!fullscreen) compactOverlay.visibility = View.GONE }
        handler.postDelayed(compactHide!!,3000)
    }
    private fun setFullscreen(enabled: Boolean) {
        if (fullscreen == enabled) return
        fullscreen = enabled
        compactHide?.let(handler::removeCallbacks)
        videoFrame.removeView(video)
        if (enabled) {
            originalOrientation = requestedOrientation
            originalUiFlags = window.decorView.systemUiVisibility
            root.visibility = View.GONE
            val frame = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
            fullRoot = frame
            addContentView(frame,android.view.ViewGroup.LayoutParams(-1,-1))
            frame.addView(video,FrameLayout.LayoutParams(-1,-1))
            val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14),dp(10),dp(14),dp(10)); setBackgroundColor(0x99000000.toInt()) }
            controls.addView(text(current?.name ?: "IPTV Player",16f),LinearLayout.LayoutParams(0,dp(44),1f))
            controls.addView(button("✕") { setFullscreen(false) }.apply { contentDescription = "Sair da tela cheia"; minWidth = dp(48); minHeight = dp(44) })
            fullscreenExit = controls
            frame.setOnClickListener { showFullscreenControls() }
            frame.addView(controls,FrameLayout.LayoutParams(-1,-2,Gravity.TOP))
            applyImmersive()
            showFullscreenControls()
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            hideControls?.let(handler::removeCallbacks)
            fullscreenExit = null
            fullRoot?.removeView(video)
            fullRoot?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
            fullRoot = null
            videoFrame.addView(video,FrameLayout.LayoutParams(-1,-1))
            root.visibility = View.VISIBLE
            window.decorView.systemUiVisibility = originalUiFlags
            requestedOrientation = originalOrientation
            showCompactControls()
        }
    }
    private fun applyImmersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && fullscreen) applyImmersive()
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (fullscreen) applyImmersive()
        else if (::videoFrame.isInitialized) {
            val width = resources.displayMetrics.widthPixels - dp(20)
            videoFrame.layoutParams = videoFrame.layoutParams.apply { height = width * 9 / 16 }
        }
    }
    private fun showFullscreenControls() {
        val exit = fullscreenExit ?: return
        exit.visibility = View.VISIBLE
        hideControls?.let(handler::removeCallbacks)
        hideControls = Runnable { exit.visibility = View.GONE }
        handler.postDelayed(hideControls!!,3000)
    }
    override fun onBackPressed() { if (fullscreen) setFullscreen(false) else if (overlayPage != null) closePage() else super.onBackPressed() }

    private fun openPage(title: String, build: (LinearLayout) -> Unit) {
        closePage()
        val frame = FrameLayout(this).apply { setBackgroundColor(bg); isClickable = true }
        ViewCompat.setOnApplyWindowInsetsListener(frame) { view, insets ->
            val safeInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom)
            insets
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16),dp(12),dp(16),dp(16)) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(button("‹") { closePage() }.apply { contentDescription = "Voltar"; minWidth = dp(48) })
        bar.addView(text(title,21f).apply { setTypeface(null,Typeface.BOLD) },LinearLayout.LayoutParams(0,dp(52),1f))
        content.addView(bar)
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        content.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        frame.addView(content,FrameLayout.LayoutParams(-1,-1))
        (window.decorView as ViewGroup).addView(frame,ViewGroup.LayoutParams(-1,-1))
        overlayPage = frame
        build(body)
    }
    private fun closePage() {
        overlayPage?.let { (it.parent as? ViewGroup)?.removeView(it) }
        overlayPage = null
    }
    private fun pageAction(body: LinearLayout, label: String, action: () -> Unit) {
        body.addView(button(label,action).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18),dp(12),dp(18),dp(12))
        },LinearLayout.LayoutParams(-1,dp(52)).apply { bottomMargin = dp(8) })
    }
    private fun sectionTitle(body: LinearLayout, label: String) {
        body.addView(text(label, 13f, palette.muted).apply {
            setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            setPadding(dp(2), dp(22), 0, dp(10))
        })
    }
    private fun showSettingsPage() {
        openPage("Configurações") { body ->
            sectionTitle(body, "PERSONALIZAÇÃO")
            pageAction(body, "Aparência · \${palette.name}") { showThemePicker() }
            body.addView(text("Escolha uma paleta para toda a interface.", 13f, palette.muted))
            sectionTitle(body, "REPRODUÇÃO")
            val keepScreen = Switch(this).apply {
                text = "Manter tela ligada durante reprodução"; setTextColor(palette.text)
                buttonTintList = android.content.res.ColorStateList.valueOf(palette.accent)
                isChecked = getSharedPreferences("mobile_ui", MODE_PRIVATE).getBoolean("keep_screen_on", true)
                setOnCheckedChangeListener { _, checked ->
                    getSharedPreferences("mobile_ui", MODE_PRIVATE).edit().putBoolean("keep_screen_on", checked).apply()
                    if (::video.isInitialized) video.keepScreenOn = checked
                }
            }
            body.addView(keepScreen, LinearLayout.LayoutParams(-1, dp(54)))
            body.addView(text("Media3 ExoPlayer · proporção de vídeo 16:9", 13f, palette.muted))
            sectionTitle(body, "CONTEÚDO")
            pageAction(body, "Gerenciar playlists") { showPlaylists() }
            sectionTitle(body, "INFORMAÇÕES")
            pageAction(body, "Sobre o aplicativo") { showAboutPage() }
            pageAction(body, "Licenças de código aberto") { showLicensesPage() }
        }
    }
    private fun showThemePicker() {
        openPage("Aparência") { body ->
            body.addView(text("Escolha seu tema", 20f, palette.text).apply {
                setTypeface(null, Typeface.BOLD); setPadding(0, dp(8), 0, dp(4))
            })
            body.addView(text("A mudança é aplicada imediatamente em toda a interface.", 13f, palette.muted)
                .apply { setPadding(0, 0, 0, dp(18)) })
            palettes.forEachIndexed { index, item ->
                val selected = index == paletteIndex
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = GradientDrawable().apply {
                        setColor(item.surface); cornerRadius = dp(18).toFloat()
                        setStroke(dp(if (selected) 2 else 1), if (selected) item.accent else withAlpha(item.muted, 75))
                    }
                    isClickable = true; isFocusable = true
                    setOnClickListener {
                        paletteIndex = index
                        getSharedPreferences("mobile_ui", MODE_PRIVATE).edit().putInt("theme_index", index).apply()
                        closePage(); recreate()
                    }
                }
                val preview = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    setPadding(dp(7), dp(5), dp(7), dp(5)); background = shape(item.bg, 12)
                }
                preview.addView(View(this).apply { background = shape(item.accent, 8) },
                    LinearLayout.LayoutParams(dp(42), dp(8)).apply { bottomMargin = dp(5) })
                preview.addView(View(this).apply { background = shape(item.muted, 8) },
                    LinearLayout.LayoutParams(dp(28), dp(5)))
                card.addView(preview, LinearLayout.LayoutParams(dp(58), dp(48)))
                val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
                labels.addView(text(item.name, 16f, item.text).apply { setTypeface(null, Typeface.BOLD) })
                labels.addView(text(if (selected) "Tema atual" else "Fundo · superfície · destaque", 12f, item.muted))
                card.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(text(if (selected) "✓" else "›", 22f, item.accent))
                body.addView(card, LinearLayout.LayoutParams(-1, dp(76)).apply { bottomMargin = dp(10) })
            }
        }
    }
    private fun showAboutPage() {
        openPage("Sobre") { body ->
            val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "desconhecida" }
                catch (_: Exception) { "desconhecida" }
            body.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(20), dp(28), dp(20), dp(28)); background = shape(surface, 22)
                addView(text("IPTV Player", 25f, palette.text).apply {
                    setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                })
                addView(text("Versão $version", 14f, palette.muted).apply {
                    gravity = Gravity.CENTER; setPadding(0, dp(7), 0, 0)
                })
            }, LinearLayout.LayoutParams(-1, dp(132)).apply { bottomMargin = dp(18) })
            sectionTitle(body, "DESENVOLVIMENTO")
            body.addView(text("Desenvolvido por Breno2840", 16f, palette.text))
            body.addView(text("Aplicativo nativo para Android, desenvolvido em Kotlin. A reprodução de mídia utiliza AndroidX Media3 ExoPlayer.", 14f, palette.muted)
                .apply { setPadding(0, dp(8), 0, 0) })
            sectionTitle(body, "CRÉDITOS")
            body.addView(text("Kotlin · AndroidX · AndroidX Media3 · Glide · Material Components", 14f, palette.text))
            sectionTitle(body, "TRANSPARÊNCIA")
            pageAction(body, "Ver licenças de código aberto") { showLicensesPage() }
        }
    }
    private fun showLicensesPage() {
        data class LibraryLicense(val name: String, val version: String, val license: String, val url: String)
        val libraries = listOf(
            LibraryLicense("AndroidX Core", "1.15.0", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("AndroidX Activity", "1.9.3", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("AndroidX RecyclerView", "1.3.2", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("AndroidX Lifecycle", "2.8.7", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("AndroidX DataStore", "1.1.1", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("AndroidX Media3 (ExoPlayer, HLS e UI)", "1.5.1", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("Kotlin", "2.0.21", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("Kotlin Coroutines", "1.9.0", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("Material Components", "1.12.0", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            LibraryLicense("Glide", "4.16.0", "BSD 2-Clause License", "https://github.com/bumptech/glide/blob/master/LICENSE"),
            LibraryLicense("JUnit (testes)", "4.13.2", "Eclipse Public License 1.0", "https://www.eclipse.org/legal/epl-v10.html")
        )
        openPage("Licenças de código aberto") { body ->
            body.addView(text("Este aplicativo utiliza bibliotecas de código aberto. Consulte os componentes, versões e respectivas licenças abaixo.", 14f, palette.muted)
                .apply { setPadding(0, dp(6), 0, dp(16)) })
            libraries.forEach { lib ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = shape(surface, 14)
                }
                card.addView(text(lib.name, 15f, palette.text).apply { setTypeface(null, Typeface.BOLD) })
                card.addView(text("Versão \${lib.version} · \${lib.license}", 12f, palette.muted)
                    .apply { setPadding(0, dp(4), 0, dp(8)) })
                card.addView(button("Consultar texto da licença ↗") {
                    try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(lib.url))) }
                    catch (_: Exception) { Toast.makeText(this, "Não foi possível abrir o link.", Toast.LENGTH_SHORT).show() }
                }.apply { gravity = Gravity.CENTER_VERTICAL; setTextSize(13f) })
                body.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
            }
            body.addView(text("Dependências transitivas adicionais também podem conter seus próprios avisos de licença.", 12f, palette.muted)
                .apply { setPadding(0, dp(8), 0, dp(18)) })
        }
    }
    private fun showPlaylists() {
        openPage("Minhas playlists") { body ->
            val status = text("Carregando playlists…",14f,0xFFBEB8CD.toInt())
            body.addView(status,LinearLayout.LayoutParams(-1,dp(44)))
            pageAction(body,"＋  Adicionar playlist") {
                AlertDialog.Builder(this).setTitle("Adicionar playlist")
                    .setItems(arrayOf("URL M3U","Arquivo local")) { _, which ->
                        if (which == 0) inputUrl() else pickLocal()
                    }.setNegativeButton("Cancelar",null).show()
            }
            scope.launch {
                val playlists = withContext(Dispatchers.IO) { store.playlists() }
                if (overlayPage == null) return@launch
                status.text = if (playlists.isEmpty()) "Nenhuma playlist cadastrada" else "${playlists.size} playlist(s)"
                val active = prefs.activePlaylist()
                for (playlist in playlists) {
                    val count = withContext(Dispatchers.IO) { store.channels(playlist.id).size }
                    val row = LinearLayout(this@MobileActivity).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12),dp(8),dp(8),dp(8)); background = shape(surface,14) }
                    val detail = text("${if (playlist.id == active) "●  " else ""}${playlist.name}\n$count canais",15f).apply { maxLines = 2 }
                    row.addView(detail,LinearLayout.LayoutParams(0,dp(58),1f))
                    row.addView(button("⋮") {
                        AlertDialog.Builder(this@MobileActivity).setTitle(playlist.name)
                            .setItems(arrayOf("Selecionar","Atualizar","Remover")) { _, choice ->
                                when (choice) {
                                    0 -> scope.launch { prefs.setActive(playlist.id); reload(); showPlaylists() }
                                    1 -> scope.launch {
                                        if (busy) return@launch
                                        busy = true; status.text = "Atualizando playlist…"
                                        try { importer.refresh(playlist); reload(); showPlaylists() }
                                        catch (_: Exception) { status.text = "Não foi possível atualizar. A lista anterior foi preservada."; Toast.makeText(this@MobileActivity,"Falha ao atualizar playlist",Toast.LENGTH_LONG).show() }
                                        finally { busy = false }
                                    }
                                    2 -> AlertDialog.Builder(this@MobileActivity).setTitle("Remover playlist?")
                                        .setMessage("Esta ação removerá os canais cadastrados nessa lista.")
                                        .setNegativeButton("Cancelar",null).setPositiveButton("Remover") { _,_ ->
                                            scope.launch {
                                                withContext(Dispatchers.IO) { store.deletePlaylist(playlist.id) }
                                                val remaining = withContext(Dispatchers.IO) { store.playlists() }
                                                if (remaining.isNotEmpty()) prefs.setActive(remaining.first().id)
                                                reload(); showPlaylists()
                                            }
                                        }.show()
                                }
                            }.setNegativeButton("Cancelar",null).show()
                    }.apply { contentDescription = "Ações da playlist ${playlist.name}"; minWidth = dp(48) })
                    body.addView(row,LinearLayout.LayoutParams(-1,dp(74)).apply { bottomMargin = dp(8) })
                }
            }
        }
    }
    private fun legacyPlaylistsDialog() {
        scope.launch {
            val playlists = withContext(Dispatchers.IO) { store.playlists() }
            val choices = playlists.map { "▶  ${it.name}" } + listOf("＋  Adicionar URL M3U","＋  Importar arquivo local")
            AlertDialog.Builder(this@MobileActivity).setTitle("Gerenciar playlists")
                .setItems(choices.toTypedArray()) { _, which ->
                    when {
                        which < playlists.size -> AlertDialog.Builder(this@MobileActivity)
                            .setTitle(playlists[which].name)
                            .setItems(arrayOf("Selecionar", "Atualizar playlist", "Remover playlist")) { _, action ->
                                if (action == 0) scope.launch { prefs.setActive(playlists[which].id); reload() }
                                else if (action == 1) scope.launch {
                                    try {
                                        importer.refresh(playlists[which]); reload()
                                        Toast.makeText(this@MobileActivity,"Playlist atualizada",Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) { Toast.makeText(this@MobileActivity,e.message ?: "Falha na atualização",Toast.LENGTH_LONG).show() }
                                }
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
                        else -> Unit
                    }
                }.setNegativeButton("Fechar",null).show()
        }
    }
    private fun showImportProgress(message: String, task: suspend () -> Int) {
        if (busy) return
        busy = true
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        val container = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(24),dp(18),dp(24),dp(18))
            addView(progress, LinearLayout.LayoutParams(dp(36),dp(36)))
            addView(text(message,14f,palette.text), LinearLayout.LayoutParams(0,dp(52),1f).apply { leftMargin = dp(18) })
        }
        val dialog = AlertDialog.Builder(this).setTitle("Importando playlist").setView(container).setCancelable(false).create()
        dialog.show()
        scope.launch {
            try {
                val count = task()
                reload()
                closePage()
                Toast.makeText(this@MobileActivity,"Playlist adicionada com sucesso: $count canais.",Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this@MobileActivity,e.message ?: "Não foi possível importar a playlist.",Toast.LENGTH_LONG).show()
            } finally {
                busy = false
                dialog.dismiss()
            }
        }
    }
    private fun inputUrl() {
        val edit = EditText(this).apply { hint = "https://servidor/lista.m3u"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Importar M3U").setView(edit)
            .setNegativeButton("Cancelar",null).setPositiveButton("Importar") { _,_ ->
                val url = edit.text.toString().trim()
                showImportProgress("Baixando e lendo os canais…") {
                    val before = withContext(Dispatchers.IO) { store.playlists().map { it.id }.toSet() }
                    val count = importer.importUrl(url)
                    val created = withContext(Dispatchers.IO) { store.playlists().firstOrNull { it.id !in before } }
                    if (created != null) prefs.setActive(created.id)
                    count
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
                showImportProgress("Lendo o arquivo e importando os canais…") {
                    val before = withContext(Dispatchers.IO) { store.playlists().map { it.id }.toSet() }
                    val count = importer.importLocal(uri)
                    val created = withContext(Dispatchers.IO) { store.playlists().firstOrNull { it.id !in before } }
                    if (created != null) prefs.setActive(created.id)
                    count
                }
            } catch (e: Exception) { Toast.makeText(this@MobileActivity,e.message ?: "Erro ao abrir o arquivo",Toast.LENGTH_LONG).show() }
        }
    }
    private inner class ChannelAdapter : RecyclerView.Adapter<ChannelAdapter.Holder>() {
        private var visible = emptyList<Channel>()
        inner class Holder(val row: LinearLayout, val logo: ImageView, val number: TextView, val name: TextView, val state: TextView) : RecyclerView.ViewHolder(row)
        override fun onCreateViewHolder(parent: android.view.ViewGroup,viewType: Int): Holder {
            val row = LinearLayout(this@MobileActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL
                setPadding(dp(10),dp(4),dp(10),dp(4))
                background = shape(surface,16)
            }
            val logo = ImageView(this@MobileActivity).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageResource(android.R.drawable.ic_menu_gallery) }
            val number = text("",14f,purple).apply { gravity = Gravity.CENTER }
            val name = text("",16f)
            val state = text("",14f,purple)
            row.addView(logo,LinearLayout.LayoutParams(dp(44),dp(40)))
            row.addView(number,LinearLayout.LayoutParams(dp(42),dp(48)))
            name.maxLines = 2
            name.ellipsize = android.text.TextUtils.TruncateAt.END
            row.addView(name,LinearLayout.LayoutParams(0,dp(42),1f))
            row.addView(state,LinearLayout.LayoutParams(dp(34),dp(48)))
            return Holder(row,logo,number,name,state)
        }
        override fun getItemCount() = visible.size
        override fun onViewRecycled(holder: Holder) { Glide.with(holder.logo).clear(holder.logo); super.onViewRecycled(holder) }
        override fun onBindViewHolder(holder: Holder,position: Int) {
            val c = visible[position]
            holder.number.text = c.number?.toString() ?: ""
            Glide.with(holder.logo).clear(holder.logo)
            if (!c.logo.isNullOrBlank()) {
                Glide.with(holder.logo).load(c.logo).diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                    .override(dp(64),dp(64)).placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery).into(holder.logo)
            } else holder.logo.setImageResource(android.R.drawable.ic_menu_gallery)
            holder.name.text = c.name
            holder.state.text = if (c.id in favorites) "♥" else "♡"
            holder.state.setOnClickListener {
                val favorite = c.id !in favorites
                favorites = if (favorite) favorites + c.id else favorites - c.id
                scope.launch { withContext(Dispatchers.IO) { store.setFavorite(c.id,favorite) } }
                filterChannels()
                notifyDataSetChanged()
            }
            holder.name.setTextColor(if (c.id == current?.id) purple else palette.text)
            holder.row.setOnClickListener { tune(c) }
            holder.row.foreground = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(withAlpha(purple, 0x44)),null,null)
            holder.row.background = shape(if (c.id == current?.id) blendColor(surface, purple, 0.18f) else surface,12)
            holder.row.layoutParams = RecyclerView.LayoutParams(-1,dp(56)).apply { bottomMargin = dp(3) }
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
    override fun onDestroy() { compactHide?.let(handler::removeCallbacks); hideControls?.let(handler::removeCallbacks); scope.cancel(); engine.release(); store.close(); super.onDestroy() }
}
