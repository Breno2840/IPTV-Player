package com.breno2840.iptv.tv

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
import com.breno2840.iptv.core.playlist.M3uSourceRepository
import com.breno2840.iptv.core.storage.IptvSourceStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvHome() }
    }
}

@Composable
private fun TvHome() {
    val context = LocalContext.current
    val store = remember { IptvSourceStore(context) }
    val repository = remember { M3uSourceRepository(context, store) }
    val sources by store.sources.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showUrlDialog by remember { mutableStateOf(false) }
    var showHttpWarning by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var pendingHttpUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Importar arquivo M3U") }
                    OutlinedButton(
                        onClick = { showUrlDialog = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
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
                                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(snapshot.source.name, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "${snapshot.entries.size} canais · " +
                                                if (snapshot.source.type.name == "LOCAL_M3U") "Arquivo local" else "URL remota",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        snapshot.entries.take(4).forEach { entry ->
                                            Text(entry.name, style = MaterialTheme.typography.bodyLarge)
                                        }
                                        if (snapshot.entries.size > 4) {
                                            Text(
                                                "e mais ${snapshot.entries.size - 4} canais",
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
                }
                Spacer(modifier = Modifier.height(1.dp))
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
