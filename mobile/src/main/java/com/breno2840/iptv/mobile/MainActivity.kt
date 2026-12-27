package com.breno2840.iptv.mobile

import android.content.Intent
import android.os.Build
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.DisposableEffect
import com.breno2840.iptv.core.model.PlaylistEntry
import com.breno2840.iptv.player.IptvPlayerEngine
import com.breno2840.iptv.player.IptvPlayerSurface
import com.breno2840.iptv.core.playlist.M3uSourceRepository
import com.breno2840.iptv.core.storage.IptvSourceStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MobileHome() ; UpdateCheckerUi("iptv-player-mobile.apk") }
    }
}

@Composable
private fun MobileHome() {
    val context = LocalContext.current
    val store = remember { IptvSourceStore(context) }
    val repository = remember { M3uSourceRepository(context, store) }
    val sources by store.sources.collectAsState(initial = emptyList())
    val onboardingPrefs = remember { context.getSharedPreferences("mobile_onboarding", android.content.Context.MODE_PRIVATE) }
    var showOnboarding by remember { mutableStateOf(!onboardingPrefs.getBoolean("completed", false)) }
    var onboardingPage by remember { mutableStateOf(0) }
    fun finishOnboarding() {
        onboardingPrefs.edit().putBoolean("completed", true).apply()
        showOnboarding = false
    }
    BackHandler(enabled = showOnboarding && onboardingPage > 0) { onboardingPage-- }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }
    var channelQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val selectedSource = sources.firstOrNull { it.source.id == selectedSourceId }
    BackHandler(enabled = selectedSource != null) {
        selectedSourceId = null
        channelQuery = ""
        selectedGroup = null
    }
    val scope = rememberCoroutineScope()

    var showUrlDialog by remember { mutableStateOf(false) }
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

    MobileTheme {
        Surface(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (showOnboarding) {
                    MobileOnboarding(
                        page = onboardingPage,
                        onNext = { if (onboardingPage < 2) onboardingPage++ else finishOnboarding() },
                        onBack = { if (onboardingPage > 0) onboardingPage-- },
                        onSkip = { finishOnboarding() }
                    )
                } else if (selectedSource == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("▶", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("IPTV Player", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Sua biblioteca pessoal",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text("Adicionar playlist", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(
                            modifier = Modifier.weight(1f).clickable(enabled = !busy) { filePicker.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(22.dp),
                            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("▣", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Arquivo M3U", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Do dispositivo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f).clickable(enabled = !busy) { showUrlDialog = true },
                            shape = RoundedCornerShape(22.dp),
                            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("↗", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                                Text("Por endereço", style = MaterialTheme.typography.titleMedium)
                                Text("Link da playlist", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (busy) Text("Importando playlist…")
                    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Suas fontes", style = MaterialTheme.typography.titleLarge)
                        Text(
                            sources.size.toString(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (sources.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("▤", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                Text("Sua biblioteca está vazia", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                                Text(
                                    "Adicione uma playlist para organizar seus canais e começar a assistir.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(sources, key = { it.source.id }) { snapshot ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Box(
                                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("▤", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(snapshot.source.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    if (snapshot.source.type.name == "LOCAL_M3U") "PLAYLIST LOCAL" else "PLAYLIST ONLINE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(snapshot.entries.size.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = {
                                                    selectedSourceId = snapshot.source.id
                                                    channelQuery = ""
                                                    selectedGroup = null
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Explorar canais  ›") }
                                            TextButton(
                                                onClick = { scope.launch { repository.remove(snapshot.source.id) } }
                                            ) { Text("Remover") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                selectedSourceId = null
                                channelQuery = ""
                                selectedGroup = null
                            }
                        ) { Text("‹  Biblioteca") }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                "${selectedSource.entries.size} canais",
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(selectedSource.source.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${selectedSource.entries.size} canais disponíveis",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = channelQuery,
                        onValueChange = { channelQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Buscar canal") },
                        placeholder = { Text("Digite o nome do canal") }
                    )

                    val availableGroups = selectedSource.entries
                        .mapNotNull { it.group?.takeIf(String::isNotBlank) }
                        .distinct()
                        .sorted()

                    if (availableGroups.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedGroup == null,
                                onClick = { selectedGroup = null },
                                label = { Text("Todos") }
                            )
                            availableGroups.forEach { group ->
                                FilterChip(
                                    selected = selectedGroup == group,
                                    onClick = { selectedGroup = if (selectedGroup == group) null else group },
                                    label = { Text(group, maxLines = 1) }
                                )
                            }
                        }
                    }

                    val filteredEntries = selectedSource.entries.filter { entry ->
                        entry.name.contains(channelQuery.trim(), ignoreCase = true) &&
                            (selectedGroup == null || entry.group == selectedGroup)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CANAIS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "${filteredEntries.size} encontrados",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (filteredEntries.isEmpty()) {
                        Text(
                            if (channelQuery.isBlank()) "Esta fonte não possui canais." else "Nenhum canal encontrado.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filteredEntries, key = { it.id }) { entry ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { startPlayback(entry) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                entry.name.firstOrNull()?.uppercase() ?: "•",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            entry.group?.takeIf { it.isNotBlank() }?.let { group ->
                                                Text(group, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            } ?: Text("Canal de TV", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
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

@Composable
private fun MobileOnboarding(
    page: Int,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    val pages = listOf(
        Triple("Sua TV, do seu jeito", "Organize e reproduza suas próprias playlists em uma experiência simples, feita para você.", "Tudo começa com sua playlist."),
        Triple("Suas playlists em um só lugar", "Adicione um arquivo M3U do dispositivo ou informe o endereço de uma playlist remota. Suas fontes ficam organizadas na biblioteca.", "Você escolhe e adiciona a fonte."),
        Triple("Encontre. Escolha. Assista.", "Abra uma playlist, busque um canal pelo nome e toque para reproduzir. O aplicativo não fornece canais: você adiciona suas próprias fontes.", "Pronto para montar sua biblioteca.")
    )
    val current = pages[page]
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onSkip) { Text("Pular") }
        }
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            OnboardingArtwork()
            Spacer(Modifier.height(36.dp))
            Text(
                current.first,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                current.second,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Text(
                current.third,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(3) { index ->
                    Surface(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .weight(if (index == page) 2f else 1f),
                        shape = MaterialTheme.shapes.small,
                        color = if (index == page) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                    ) {}
                }
            }
            Button(
                onClick = onNext,
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(if (page == 2) "Começar" else "Avançar")
            }
            if (page > 0) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Voltar") }
            }
        }
    }
}

@Composable
private fun OnboardingArtwork() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.height(190.dp).fillMaxWidth(0.78f),
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.primaryContainer
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(30.dp)) {
            val w = size.width
            val h = size.height
            drawLine(
                color = scheme.primary,
                start = Offset(w * 0.38f, h * 0.12f),
                end = Offset(w * 0.5f, h * 0.28f),
                strokeWidth = 5f
            )
            drawLine(
                color = scheme.primary,
                start = Offset(w * 0.62f, h * 0.12f),
                end = Offset(w * 0.5f, h * 0.28f),
                strokeWidth = 5f
            )
            drawRoundRect(
                color = scheme.primary,
                topLeft = Offset(w * 0.12f, h * 0.25f),
                size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.58f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f),
                style = Stroke(width = 7f)
            )
            val play = Path().apply {
                moveTo(w * 0.45f, h * 0.39f)
                lineTo(w * 0.45f, h * 0.68f)
                lineTo(w * 0.65f, h * 0.535f)
                close()
            }
            drawPath(play, color = scheme.primary)
            drawLine(
                color = scheme.primary,
                start = Offset(w * 0.39f, h * 0.91f),
                end = Offset(w * 0.61f, h * 0.91f),
                strokeWidth = 6f
            )
        }
    }
}

@Composable
private fun MobileTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val darkTheme = androidx.compose.foundation.isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = Color(0xFFA9D0C2),
            onPrimary = Color(0xFF12372E),
            primaryContainer = Color(0xFF2C5147),
            onPrimaryContainer = Color(0xFFC5EBDD),
            secondary = Color(0xFFB8CCC3),
            onSecondary = Color(0xFF23352F),
            secondaryContainer = Color(0xFF394B44),
            onSecondaryContainer = Color(0xFFD4E8DE),
            background = Color(0xFF101512),
            onBackground = Color(0xFFE0E5E0),
            surface = Color(0xFF101512),
            onSurface = Color(0xFFE0E5E0),
            surfaceVariant = Color(0xFF3E4943),
            onSurfaceVariant = Color(0xFFBECAC2),
            outline = Color(0xFF89958D)
        )
        else -> lightColorScheme(
            primary = Color(0xFF42665D),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFCDE9DF),
            onPrimaryContainer = Color(0xFF002019),
            secondary = Color(0xFF52645E),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD5E8DF),
            onSecondaryContainer = Color(0xFF0F1F1A),
            background = Color(0xFFF7F8F5),
            onBackground = Color(0xFF191D1B),
            surface = Color(0xFFF7F8F5),
            onSurface = Color(0xFF191D1B),
            surfaceVariant = Color(0xFFE1E8E2),
            onSurfaceVariant = Color(0xFF414944),
            outline = Color(0xFF717A73)
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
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
