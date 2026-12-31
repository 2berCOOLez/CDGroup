package com.example.cdgroup

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.example.cdgroup.feature.common.AppUpdateDialog
import com.example.cdgroup.feature.common.AppUpdateSettings
import java.io.File
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal class AndroidAppUpdates(private val activity: ComponentActivity) {
    private val preferences by lazy { activity.getSharedPreferences("app_updates", 0) }
    private var checking by mutableStateOf(false)
    private var installing by mutableStateOf(false)
    private var offered by mutableStateOf<Release?>(null)
    private var pendingPermission = false
    private var message by mutableStateOf<String?>(null)
    private val installPermission = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        pendingPermission = false
        val release = offered ?: return@registerForActivityResult
        if (activity.packageManager.canRequestPackageInstalls()) {
            downloadAndInstall(release)
        } else {
            message = "Для установки обновления разрешите CDGroup устанавливать приложения."
        }
    }

    val settings: AppUpdateSettings
        get() = AppUpdateSettings(BuildConfig.VERSION_NAME, checking) { check(manual = true) }

    fun onCreate(state: Bundle?) {
        val code = state?.getInt("update_permission_version") ?: 0
        val name = state?.getString("update_permission_name")
        if (code > BuildConfig.VERSION_CODE && name != null) {
            offered = Release(code, name)
            pendingPermission = true
        } else {
            check()
        }
    }

    fun saveState(state: Bundle) {
        if (!pendingPermission) return
        offered?.let { release ->
            state.putInt("update_permission_version", release.code)
            state.putString("update_permission_name", release.name)
        }
    }

    fun check(manual: Boolean = false) {
        if (checking || installing) return
        checking = true
        activity.lifecycleScope.launch {
            try {
                val release = withContext(Dispatchers.IO) { latestRelease() }
                when {
                    release.code <= BuildConfig.VERSION_CODE -> {
                        if (manual) message = "У вас установлена актуальная версия."
                    }
                    manual || release.code != preferences.getInt("skipped_version", 0) -> offered = release
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (manual) message = "Не удалось проверить обновления. Попробуйте ещё раз."
            } finally {
                checking = false
            }
        }
    }

    @Composable
    fun Dialog() {
        val status = message
        val release = offered
        if (status != null) {
            AlertDialog(
                onDismissRequest = { message = null },
                text = { Text(status) },
                confirmButton = { TextButton(onClick = { message = null }) { Text("Понятно") } }
            )
        } else if (release != null) {
            AppUpdateDialog(
                versionName = release.name,
                downloading = installing,
                onUpdate = { requestInstall(release) },
                onSkip = {
                    preferences.edit { putInt("skipped_version", release.code) }
                    offered = null
                },
                onDismiss = { offered = null }
            )
        }
    }

    private fun requestInstall(release: Release) {
        if (activity.packageManager.canRequestPackageInstalls()) {
            downloadAndInstall(release)
        } else {
            try {
                pendingPermission = true
                installPermission.launch(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${activity.packageName}".toUri())
                )
            } catch (_: android.content.ActivityNotFoundException) {
                pendingPermission = false
                message = "На этом устройстве не удалось открыть разрешение на установку."
            }
        }
    }

    private fun downloadAndInstall(release: Release) {
        if (installing) return
        installing = true
        activity.lifecycleScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) { download(release) }
                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.updates", apk)
                activity.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
                offered = null
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "Не удалось скачать или открыть обновление. Попробуйте ещё раз."
            } finally {
                installing = false
            }
        }
    }

    private fun latestRelease(): Release {
        val metadata = get("update.json") { connection ->
            connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        }
        val code = metadata.getInt("versionCode")
        val name = metadata.getString("versionName")
        require(code > 0 && name.isNotBlank())
        return Release(code, name)
    }

    private fun download(release: Release): File {
        val directory = File(activity.cacheDir, "updates")
        directory.mkdirs()
        val apk = File(directory, "cdgroup-${release.code}.apk")
        val partial = File.createTempFile("cdgroup-", ".apk", directory)
        try {
            get("app-release.apk") { connection ->
                connection.inputStream.use { input ->
                    partial.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val info = activity.packageManager.getPackageArchiveInfo(partial.path, 0)
            if (info == null || info.packageName != activity.packageName ||
                PackageInfoCompat.getLongVersionCode(info) != release.code.toLong()
            ) {
                throw IOException("APK does not match the update metadata")
            }
            if (!partial.renameTo(apk)) throw IOException("Could not move downloaded APK")
            return apk
        } finally {
            partial.delete()
        }
    }

    private fun <T> get(asset: String, read: (HttpsURLConnection) -> T): T {
        val connection = URL("https://github.com/2berCOOLez/CDGroup/releases/latest/download/$asset")
            .openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            return read(connection)
        } finally {
            connection.disconnect()
        }
    }

    private data class Release(val code: Int, val name: String)
}
