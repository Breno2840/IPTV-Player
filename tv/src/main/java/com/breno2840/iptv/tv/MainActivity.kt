package com.breno2840.iptv.tv

import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import com.breno2840.iptv.core.storage.TvPlaybackStore
import com.breno2840.iptv.core.model.PlaylistEntry
import com.breno2840.iptv.player.IptvPlayerEngine
import com.breno2840.iptv.player.IptvPlayerSurface
import com.breno2840.iptv.core.playlist.M3uSourceRepository
import com.breno2840.iptv.core.storage.IptvSourceStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvHome() ; UpdateCheckerUi("iptv-player-tv.apk") }
    }
}

@Composable
private fun TvHome() {
    val context = LocalContext.current
    val store = remember { IptvSourceStore(context) }
    val repository = remember { M3uSourceRepository(context, store) }
    val playbackStore = remember { TvPlaybackStore(context) }
    val lastPlayed by playbackStore.lastPlayed.collectAsState(initial = null)
    val skipOfflineOnStartup by playbackStore.skipOfflineOnStartup.collectAsState(initial = false)
    val accessibilityMode by playbackStore.accessibilityMode.collectAsState(initial = false)
    val sources by store.sources.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showUrlDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var settingsInteractionCount by remember { mutableStateOf(0) }
    var showHttpWarning by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var pendingHttpUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var showChannelOverlay by remember { mutableStateOf(true) }
    var selectedEntry by remember { mutableStateOf<PlaylistEntry?>(null) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }
    var browsingSourceId by remember { mutableStateOf<String?>(null) }
    var resumeAttempted by remember { mutableStateOf(false) }
    var pendingHttpStream by remember { mutableStateOf<Pair<String, PlaylistEntry>?>(null) }
    var autoResumeFlow by remember { mutableStateOf(false) }
    var autoSkipTriedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showStreamHttpWarning by remember { mutableStateOf(false) }
    val playerEngine = remember(context) { IptvPlayerEngine(context) }
    val latestSkipOfflineOnStartup by rememberUpdatedState(skipOfflineOnStartup)

    LaunchedEffect(selectedEntry?.id) {
        if (selectedEntry != null) {
            showChannelOverlay = true
            delay(3_500)
            showChannelOverlay = false
        }
    }

    LaunchedEffect(showSettingsDialog, settingsInteractionCount) {
        if (showSettingsDialog) {
            delay(20_000)
            showSettingsDialog = false
        }
    }

    fun startPlayback(
        entry: PlaylistEntry,
        sourceId: String,
        allowHttp: Boolean = false,
        isAutoSkip: Boolean = false
    ) {
        if (!isAutoSkip) {
            resumeAttempted = true
            autoResumeFlow = false
            autoSkipTriedIds = setOf(entry.id)
        } else {
            autoSkipTriedIds = autoSkipTriedIds + entry.id
        }
        if (entry.streamUrl.startsWith("http://", ignoreCase = true) && !allowHttp) {
            pendingHttpStream = sourceId to entry
            showStreamHttpWarning = true
            return
        }
        playbackError = null
        try {
            playerEngine.play(entry.streamUrl)
            selectedEntry = entry
            selectedSourceId = sourceId
        } catch (error: Exception) {
            playbackError = error.message ?: "Não foi possível iniciar a reprodução."
        }
    }

    fun switchChannel(delta: Int) {
        val current = selectedEntry ?: return
        val sourceId = selectedSourceId ?: return
        val entries = sources.firstOrNull { it.source.id == sourceId }?.entries.orEmpty()
        if (entries.isEmpty()) return
        val currentIndex = entries.indexOfFirst { it.id == current.id }
        if (currentIndex < 0) return
        val nextIndex = (currentIndex + delta + entries.size) % entries.size
        startPlayback(entries[nextIndex], sourceId)
        showChannelOverlay = true
    }

    fun tryNextChannel(sourceId: String, failedEntry: PlaylistEntry) {
        val source = sources.firstOrNull { it.source.id == sourceId }
        val entries = source?.entries.orEmpty()
        val failedIndex = entries.indexOfFirst { it.id == failedEntry.id }
        if (failedIndex < 0 || entries.isEmpty()) {
            autoResumeFlow = false
            playbackError = "O último canal está indisponível e não foi possível localizar os próximos canais."
            return
        }
        autoSkipTriedIds = autoSkipTriedIds + failedEntry.id
        val ordered = entries.drop(failedIndex + 1) + entries.take(failedIndex + 1)
        val next = ordered.firstOrNull { it.id !in autoSkipTriedIds }
        if (next == null) {
            autoResumeFlow = false
            playerEngine.pause()
            playbackError = "Nenhum canal disponível foi encontrado nesta playlist."
            return
        }
        startPlayback(next, sourceId, isAutoSkip = true)
    }

    DisposableEffect(playerEngine) {
        playerEngine.onPlaybackError = { message -> playbackError = message }
        playerEngine.onPlaybackUnavailable = {
            val entry = selectedEntry
            val sourceId = selectedSourceId
            if (autoResumeFlow && latestSkipOfflineOnStartup && entry != null && sourceId != null ) {
                playbackError = null
                tryNextChannel(sourceId, entry)
            }
        }
        playerEngine.onPlaybackReady = {
            autoResumeFlow = false
            playbackError = null
            val entry = selectedEntry
            val sourceId = selectedSourceId
            if (entry != null && sourceId != null) {
                scope.launch { playbackStore.save(sourceId, entry.id) }
            }
        }
        onDispose { playerEngine.release() }
    }

    LaunchedEffect(sources, lastPlayed, skipOfflineOnStartup) {
        if (!resumeAttempted && lastPlayed != null && sources.isNotEmpty()) {
            val saved = lastPlayed!!
            val source = sources.firstOrNull { it.source.id == saved.sourceId }
            val entry = source?.entries?.firstOrNull { it.id == saved.entryId }
            if (entry != null) {
                autoResumeFlow = skipOfflineOnStartup
                startPlayback(entry, saved.sourceId, isAutoSkip = true)
            }
            resumeAttempted = true
        }
    }

    fun importRemote(value: String, allowHttp: Boolean) {
        scope.launch {
            busy = true
            errorMessage = null
            try {
                repository.addRemote(value, allowHttp)
                url = ""
                showUrlDialog = false
                showHttpWarning = false
            } catch (error: Exception) {
                errorMessage = error.message ?: "Não foi possível importar a playlist."
            } finally {
                busy = false
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                errorMessage = null
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    repository.importLocal(uri, documentName(context, uri))
                } catch (error: Exception) {
                    errorMessage = error.message ?: "Não foi possível importar o arquivo."
                } finally {
                    busy = false
                }
            }
        }
    }

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                val nativeEvent = event.nativeKeyEvent
                if (nativeEvent.action == AndroidKeyEvent.ACTION_DOWN && selectedEntry != null &&
                    (nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP ||
                        nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_CHANNEL_UP)
                ) {
                    switchChannel(1)
                    true
                } else if (nativeEvent.action == AndroidKeyEvent.ACTION_DOWN && selectedEntry != null &&
                    (nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN ||
                        nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_CHANNEL_DOWN)
                ) {
                    switchChannel(-1)
                    true
                } else if (nativeEvent.action == AndroidKeyEvent.ACTION_DOWN && selectedEntry != null &&
                    nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_BACK
                ) {
                    playerEngine.pause()
                    selectedEntry = null
                    selectedSourceId = null
                    true
                } else if (nativeEvent.action == AndroidKeyEvent.ACTION_DOWN &&
                    browsingSourceId != null && nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_BACK
                ) {
                    browsingSourceId = null
                    true
                } else if (nativeEvent.action == AndroidKeyEvent.ACTION_DOWN &&
                    (nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_MENU ||
                        nativeEvent.keyCode == AndroidKeyEvent.KEYCODE_SETTINGS)
                ) {
                    showSettingsDialog = !showSettingsDialog
                    settingsInteractionCount++
                    true
                } else {
                    if (nativeEvent.action == AndroidKeyEvent.ACTION_DOWN && showSettingsDialog) {
                        settingsInteractionCount++
                    }
                    false
                }
            },
            color = MaterialTheme.colorScheme.background
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 38.dp),
                horizontalArrangement = Arrangement.spacedBy(48.dp)
            ) {
                Column(
                    modifier = Modifier.weight(0.9f),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text("IPTV Player", style = MaterialTheme.typography.displaySmall)
                    Text(
                        "Biblioteca de canais",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().then(if (accessibilityMode) Modifier.height(68.dp) else Modifier)
                    ) { Text("Importar arquivo M3U") }
                    OutlinedButton(
                        onClick = { showSettingsDialog = true; settingsInteractionCount++ },
                        modifier = Modifier.fillMaxWidth().then(if (accessibilityMode) Modifier.height(68.dp) else Modifier)
                    ) { Text("Configurações") }
                    OutlinedButton(
                        onClick = { showUrlDialog = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().then(if (accessibilityMode) Modifier.height(68.dp) else Modifier)
                    ) { Text("Adicionar playlist por URL") }
                    if (busy) Text("Importando playlist…")
                    errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    Text(
                        "Use as setas e o botão de confirmação do controle remoto para navegar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val browsingSource = sources.firstOrNull { it.source.id == browsingSourceId }
                    if (browsingSource == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Fontes adicionadas", style = MaterialTheme.typography.headlineSmall)
                            Text(sources.size.toString(), style = MaterialTheme.typography.titleMedium)
                        }
                        if (sources.isEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Nenhuma playlist", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Adicione um arquivo M3U ou informe o endereço da sua playlist para montar a biblioteca.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(sources, key = { it.source.id }) { snapshot ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(if (accessibilityMode) 28.dp else 20.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(snapshot.source.name, style = MaterialTheme.typography.titleLarge)
                                            Text(
                                                "${snapshot.entries.size} canais · " +
                                                    if (snapshot.source.type.name == "LOCAL_M3U") "Arquivo local" else "URL remota",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Button(
                                                onClick = { browsingSourceId = snapshot.source.id },
                                                modifier = Modifier.fillMaxWidth().then(if (accessibilityMode) Modifier.height(68.dp) else Modifier)
                                            ) { Text("Abrir canais", style = if (accessibilityMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge) }
                                            TextButton(
                                                onClick = {
                                                    scope.launch { repository.remove(snapshot.source.id) }
                                                }
                                            ) { Text("Remover fonte") }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = { browsingSourceId = null }) {
                                Text("Voltar às fontes")
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(browsingSource.source.name, style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "${browsingSource.entries.size} canais",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (browsingSource.entries.isEmpty()) {
                            Text("Esta playlist não contém canais.")
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(browsingSource.entries, key = { it.id }) { entry ->
                                    Button(
                                        onClick = { startPlayback(entry, browsingSource.source.id) },
                                        modifier = Modifier.fillMaxWidth().then(if (accessibilityMode) Modifier.height(76.dp) else Modifier)
                                    ) {
                                        Text(
                                            entry.name,
                                            style = if (accessibilityMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(1.dp))
            }
        }
    }

    if (showStreamHttpWarning) {
        AlertDialog(
            onDismissRequest = { showStreamHttpWarning = false; pendingHttpStream = null },
            title = { Text("Transmissão sem criptografia") },
            text = {
                Text("Este canal usa HTTP. O fluxo pode ser interceptado ou modificado na rede. Deseja reproduzir mesmo assim?")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingHttpStream?.let { (sourceId, entry) ->
                        startPlayback(entry, sourceId, allowHttp = true, isAutoSkip = autoResumeFlow)
                    }
                    pendingHttpStream = null
                    showStreamHttpWarning = false
                }) { Text("Aceitar e reproduzir") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingHttpStream = null
                    showStreamHttpWarning = false
                }) { Text("Cancelar") }
            }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Configurações da TV") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Modo acessível", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Aumenta textos e botões para facilitar o uso com o controle remoto.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = accessibilityMode,
                            onCheckedChange = { enabled ->
                                scope.launch { playbackStore.setAccessibilityMode(enabled) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Pular canais offline ao iniciar", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Se o último canal estiver realmente indisponível, tenta os próximos canais da mesma playlist. Travamentos e conexões lentas não provocam o salto.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = skipOfflineOnStartup,
                            onCheckedChange = { enabled -> scope.launch { playbackStore.setSkipOfflineOnStartup(enabled) } }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Fechar") } }
        )
    }

    selectedEntry?.let { entry ->
        Dialog(
            onDismissRequest = {
                playerEngine.pause()
                selectedEntry = null
                selectedSourceId = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                    val key = event.nativeKeyEvent
                    if (key.action != AndroidKeyEvent.ACTION_DOWN) {
                        false
                    } else {
                        when (key.keyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_UP,
                            AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                                switchChannel(1)
                                true
                            }
                            AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                            AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                                switchChannel(-1)
                                true
                            }
                            AndroidKeyEvent.KEYCODE_BACK -> {
                                playerEngine.pause()
                                selectedEntry = null
                                selectedSourceId = null
                                true
                            }
                            AndroidKeyEvent.KEYCODE_MENU,
                            AndroidKeyEvent.KEYCODE_SETTINGS -> {
                                showSettingsDialog = true
                                settingsInteractionCount++
                                true
                            }
                            else -> false
                        }
                    }
                },
                color = Color.Black
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    IptvPlayerSurface(
                        engine = playerEngine,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (showChannelOverlay) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 36.dp, top = 28.dp),
                            color = Color.Black.copy(alpha = 0.58f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = entry.name,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                    }
                    playbackError?.let { message ->
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(24.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = message,
                                modifier = Modifier.padding(16.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showUrlDialog = false },
            title = { Text("Adicionar playlist M3U") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Endereço da playlist") },
                        placeholder = { Text("https://servidor.com/lista.m3u") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "HTTPS é recomendado. O endereço será armazenado de forma criptografada.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = url.isNotBlank() && !busy,
                    onClick = {
                        val value = url.trim()
                        if (value.startsWith("http://", ignoreCase = true)) {
                            pendingHttpUrl = value
                            showUrlDialog = false
                            showHttpWarning = true
                        } else {
                            importRemote(value, false)
                        }
                    }
                ) { Text(if (busy) "Importando…" else "Continuar") }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showHttpWarning) {
        AlertDialog(
            onDismissRequest = { showHttpWarning = false },
            title = { Text("Conexão sem criptografia") },
            text = {
                Text(
                    "Esta playlist usa HTTP. O endereço e o conteúdo trafegam sem criptografia e " +
                        "podem ser interceptados ou modificados na rede. Prefira HTTPS. " +
                        "Deseja continuar mesmo assim?"
                )
            },
            confirmButton = {
                TextButton(onClick = { importRemote(pendingHttpUrl, true) }) {
                    Text("Aceitar e importar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHttpWarning = false }) { Text("Voltar") }
            }
        )
    }
}

private fun documentName(context: android.content.Context, uri: Uri): String {
    var name = "Playlist local"
    val cursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)
    cursor?.use {
        val column = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (column >= 0 && it.moveToFirst()) name = it.getString(column) ?: name
    }
    return name
}
