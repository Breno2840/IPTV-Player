package com.breno2840.iptv.mobile

import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.DisposableEffect
import com.breno2840.iptv.core.model.PlaylistEntry
import com.breno2840.iptv.core.device.DeviceModeDetector
import com.breno2840.iptv.core.storage.DeviceModeStore
import com.breno2840.iptv.player.IptvPlayerEngine
import com.breno2840.iptv.player.IptvPlayerSurface
import com.breno2840.iptv.core.playlist.M3uSourceRepository
import com.breno2840.iptv.core.storage.IptvSourceStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MobileHome() }
    }
}

@Composable
private fun MobileHome() {
    val context = LocalContext.current
    val store = remember { IptvSourceStore(context) }
    val repository = remember { M3uSourceRepository(context, store) }
    val deviceModeStore = remember { DeviceModeStore(context) }
    val forceTvMode by deviceModeStore.forceTvMode.collectAsState(initial = false)
    val detectedTvDevice = remember(context) { DeviceModeDetector.isTelevision(context) }
    val useTvLayout = forceTvMode || detectedTvDevice
    val sources by store.sources.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showUrlDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showHttpWarning by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var pendingHttpUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var selectedEntry by remember { mutableStateOf<PlaylistEntry?>(null) }
    var pendingHttpStream by remember { mutableStateOf<PlaylistEntry?>(null) }
    var showStreamHttpWarning by remember { mutableStateOf(false) }
    val playerEngine = remember(context) { IptvPlayerEngine(context) }

    DisposableEffect(playerEngine) {
        playerEngine.onPlaybackError = { message -> playbackError = message }
        onDispose { playerEngine.release() }
    }

    fun startPlayback(entry: PlaylistEntry, allowHttp: Boolean = false) {
        if (entry.streamUrl.startsWith("http://", ignoreCase = true) && !allowHttp) {
            pendingHttpStream = entry
            showStreamHttpWarning = true
            return
        }
        playbackError = null
        try {
            playerEngine.play(entry.streamUrl)
            selectedEntry = entry
        } catch (error: Exception) {
            playbackError = error.message ?: "Não foi possível iniciar a reprodução."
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
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(
                    horizontal = if (useTvLayout) 48.dp else 20.dp,
                    vertical = if (useTvLayout) 36.dp else 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (useTvLayout) 22.dp else 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("IPTV Player", style = if (useTvLayout) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium)
                    Text(
                        "Sua biblioteca de canais",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).then(
                            if (useTvLayout) Modifier.height(60.dp) else Modifier
                        )
                    ) { Text("Arquivo M3U") }
                    OutlinedButton(
                        onClick = { showUrlDialog = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).then(
                            if (useTvLayout) Modifier.height(60.dp) else Modifier
                        )
                    ) { Text("Adicionar URL") }
                }

                TextButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.fillMaxWidth().then(
                        if (useTvLayout) Modifier.height(56.dp) else Modifier
                    )
                ) {
                    Text("Configurações", style = if (useTvLayout) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge)
                }

                if (busy) Text("Importando playlist…")
                errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Fontes", style = MaterialTheme.typography.titleLarge)
                    Text(
                        sources.size.toString(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (sources.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Sua biblioteca está vazia", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Importe um arquivo M3U do dispositivo ou adicione o endereço de uma playlist.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(if (useTvLayout) 16.dp else 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(sources, key = { it.source.id }) { snapshot ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(if (useTvLayout) 24.dp else 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(if (useTvLayout) 12.dp else 8.dp)
                                ) {
                                    Text(snapshot.source.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${snapshot.entries.size} canais · " +
                                            if (snapshot.source.type.name == "LOCAL_M3U") "Arquivo local" else "URL remota",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    snapshot.entries.forEach { entry ->
                                        TextButton(onClick = { startPlayback(entry) }) {
                                            Text(entry.name, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    if (snapshot.entries.size > 3) {
                                        Text(
                                            "e mais ${snapshot.entries.size - 3} canais",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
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
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Configurações") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        if (detectedTvDevice) {
                            "Este dispositivo foi identificado automaticamente como uma Android TV ou TV Box."
                        } else {
                            "O modo automático identificou este dispositivo como celular ou tablet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Forçar Modo Android TV", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Ative para usar a apresentação adaptada à TV mesmo quando a detecção automática não reconhecer sua TV Box. Desative para voltar ao modo automático.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = forceTvMode,
                            onCheckedChange = { enabled ->
                                scope.launch { deviceModeStore.setForceTvMode(enabled) }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Fechar") }
            }
        )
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
                    pendingHttpStream?.let { startPlayback(it, allowHttp = true) }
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

    selectedEntry?.let { entry ->
        Dialog(onDismissRequest = {
            playerEngine.pause()
            selectedEntry = null
        }) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(entry.name, style = MaterialTheme.typography.titleLarge)
                    IptvPlayerSurface(
                        engine = playerEngine,
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                    )
                    playbackError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { playerEngine.pause() }) { Text("Pausar") }
                        Button(onClick = { playerEngine.resume() }) { Text("Continuar") }
                        TextButton(onClick = {
                            playerEngine.pause()
                            selectedEntry = null
                        }) { Text("Fechar") }
                    }
                }
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showUrlDialog = false },
            title = { Text("Adicionar playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Endereço M3U") },
                        placeholder = { Text("https://exemplo.com/lista.m3u") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "HTTPS é recomendado. O endereço será armazenado de forma criptografada.",
                        style = MaterialTheme.typography.bodySmall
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
