package de.aze.obd.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import de.aze.obd.BuildConfig
import de.aze.obd.core.update.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(val version: String, val notes: String, val apkUrl: String, val apkSize: Long)

/**
 * App-Updates über GitHub Releases.
 * Die neue APK muss mit demselben Schlüssel signiert sein – sonst lehnt Android das Update ab.
 */
class Updater(private val context: Context) {

    val installedVersion: String = BuildConfig.VERSION_NAME

    /** Debug-Builds haben eine andere Paket-ID und werden nicht über Releases aktualisiert. */
    val isSupported: Boolean = !BuildConfig.DEBUG

    /** @return neues Release oder null, wenn die App aktuell ist. */
    suspend fun check(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val conn = (URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AZE-OBD/${BuildConfig.VERSION_NAME}")
        }
        try {
            when (conn.responseCode) {
                200 -> Unit
                404 -> return@withContext null // noch kein Release veröffentlicht
                else -> throw IllegalStateException("GitHub antwortet mit Code ${conn.responseCode}")
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            if (!AppVersion.isNewer(tag, installedVersion)) return@withContext null
            val assets = json.optJSONArray("assets") ?: return@withContext null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                if (name.endsWith(".apk")) {
                    return@withContext ReleaseInfo(
                        version = tag.removePrefix("v"),
                        notes = json.optString("body").ifBlank { "Keine Beschreibung." },
                        apkUrl = asset.getString("browser_download_url"),
                        apkSize = asset.optLong("size"),
                    )
                }
            }
            null
        } finally {
            conn.disconnect()
        }
    }

    suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "AZE-OBD-${release.version}.apk")
        var url = URL(release.apkUrl)
        var connection: HttpURLConnection? = null
        var redirects = 0
        while (true) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "AZE-OBD/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..399 && redirects < 5) {
                url = URL(url, conn.getHeaderField("Location"))
                conn.disconnect()
                redirects++
                continue
            }
            if (code != 200) throw IllegalStateException("Download fehlgeschlagen (Code $code)")
            connection = conn
            break
        }
        val conn = connection ?: throw IllegalStateException("Download fehlgeschlagen")
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
        conn.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    done += n
                    if (total > 0) onProgress(done.toFloat() / total)
                }
            }
        }
        conn.disconnect()
        target
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
