package com.breno2840.iptv.mobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class AppRelease(val version: String, val versionCode: Long, val notes: String, val apkUrl: String)

@Composable
internal fun UpdateCheckerUi(assetName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<AppRelease?>(null) }
    var downloaded by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        update = withContext(Dispatchers.IO) { findUpdate(context, assetName) }
    }

    val release = update
    if (release != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) update = null },
            title = { Text("Atualização disponível") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("Versão ${release.version} do IPTV Player está disponível.")
                    if (release.notes.isNotBlank()) {
                        Text(release.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (busy) Text("Preparando atualização…")
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    scope.launch {
                        busy = true
                        message = null
                        try {
                            val apk = withContext(Dispatchers.IO) {
                                downloaded ?: downloadUpdate(context, release.apkUrl).also { downloaded = it }
                            }
                            installUpdate(context, apk)
                        } catch (error: Exception) {
                            message = error.message ?: "Não foi possível preparar a atualização."
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(if (downloaded == null) "Baixar e instalar" else "Instalar") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { update = null }) { Text("Depois") } }
        )
    }
}

private fun findUpdate(context: Context, assetName: String): AppRelease? {
    val connection = (URL("https://api.github.com/repos/Breno2840/IPTVPlayer/releases/latest").openConnection() as HttpURLConnection)
    connection.connectTimeout = 10000
    connection.readTimeout = 10000
    connection.setRequestProperty("Accept", "application/vnd.github+json")
    connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
    return try {
        if (connection.responseCode !in 200..299) return null
        val json = connection.inputStream.bufferedReader().use { it.readText() }.let(::JSONObject)
        val tag = json.optString("tag_name")
        val match = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$").matchEntire(tag) ?: return null
        val code = match.groupValues[1].toLong() * 10000L +
            match.groupValues[2].toLong() * 100L + match.groupValues[3].toLong()
        val installed = if (Build.VERSION.SDK_INT >= 28) {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toLong()
        }
        if (code <= installed) return null
        val assets = json.optJSONArray("assets") ?: return null
        var apkUrl: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.getJSONObject(index)
            if (asset.optString("name") == assetName) {
                apkUrl = asset.optString("browser_download_url")
                break
            }
        }
        val safeUrl = apkUrl?.takeIf { it.startsWith("https://github.com/") } ?: return null
        AppRelease(tag, code, json.optString("body"), safeUrl)
    } catch (_: Exception) {
        null
    } finally {
        connection.disconnect()
    }
}

private fun downloadUpdate(context: Context, downloadUrl: String): File {
    val connection = (URL(downloadUrl).openConnection() as HttpURLConnection)
    connection.instanceFollowRedirects = true
    connection.connectTimeout = 15000
    connection.readTimeout = 30000
    try {
        connection.connect()
        if (connection.responseCode !in 200..299) error("Falha ao baixar o APK (${connection.responseCode}).")
        val folder = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(folder, "iptv-player-update.apk")
        connection.inputStream.use { input -> apk.outputStream().use { output -> input.copyTo(output) } }
        if (apk.length() < 1024) {
            apk.delete()
            error("O arquivo de atualização está incompleto.")
        }
        return apk
    } finally {
        connection.disconnect()
    }
}

private fun installUpdate(context: Context, apk: File) {
    if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
        val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(settingsIntent)
        error("Permita instalar aplicativos desta fonte e toque em Instalar novamente.")
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
    val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
