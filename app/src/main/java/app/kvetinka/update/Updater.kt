package app.kvetinka.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import app.kvetinka.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks the public releases-only repository for a newer signed APK, downloads it and hands it
 * to Android's installer. The APK is signed with the same key, so it installs over this one and
 * keeps all your recipes.
 */
object Updater {
    private const val LATEST = "https://api.github.com/repos/elecloud9/kvetinka-releases/releases/latest"
    private const val FILE = "kvetinka_settings"
    private const val KEY_LAST_CHECK = "update_last_check"

    data class Release(val versionName: String, val versionCode: Int, val apkUrl: String, val notes: String)

    sealed interface Check {
        data class Available(val release: Release) : Check
        data object UpToDate : Check
        data class Failed(val reason: String) : Check
    }

    /** Asset names look like kvetinka-0.1.5-42.apk, where 42 is the build number. */
    internal fun versionCodeOf(assetName: String): Int? =
        Regex("""^kvetinka-.+-(\d+)\.apk$""").find(assetName)?.groupValues?.get(1)?.toIntOrNull()

    internal fun parse(json: String): Release? {
        val o = JSONObject(json)
        val assets = o.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val code = versionCodeOf(a.optString("name")) ?: continue
            return Release(
                versionName = o.optString("tag_name").removePrefix("v"),
                versionCode = code,
                apkUrl = a.optString("browser_download_url"),
                notes = o.optString("body"),
            )
        }
        return null
    }

    suspend fun check(context: Context): Check = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                when (conn.responseCode) {
                    200 -> {
                        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                            .putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
                        val r = parse(conn.inputStream.bufferedReader().readText())
                            ?: return@runCatching Check.UpToDate
                        if (r.versionCode > BuildConfig.VERSION_CODE) Check.Available(r) else Check.UpToDate
                    }
                    404 -> Check.UpToDate // No releases published yet.
                    else -> Check.Failed("GitHub answered ${conn.responseCode}")
                }
            } finally { conn.disconnect() }
        }.getOrElse { Check.Failed("No connection") }
    }

    /** At most twice a day, for the automatic check when the app opens. */
    fun dueForAutoCheck(context: Context): Boolean {
        val last = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(KEY_LAST_CHECK, 0)
        return System.currentTimeMillis() - last > 12 * 60 * 60 * 1000L
    }

    /** Downloads the APK into the app's cache. [progress] gets 0..1. */
    suspend fun download(context: Context, release: Release, progress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val out = File(dir, "kvetinka-${release.versionName}.apk")
            var url = URL(release.apkUrl)
            var conn = url.openConnection() as HttpURLConnection
            // GitHub redirects downloads to its file servers.
            repeat(5) {
                conn.instanceFollowRedirects = false
                if (conn.responseCode in 300..399) {
                    url = URL(url, conn.getHeaderField("Location")); conn.disconnect()
                    conn = url.openConnection() as HttpURLConnection
                }
            }
            val total = conn.contentLengthLong.takeIf { it > 0 }
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024); var done = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        output.write(buf, 0, n); done += n
                        total?.let { progress(done.toFloat() / it) }
                    }
                }
            }
            conn.disconnect()
            out
        }.getOrNull()
    }

    /** Android asks once whether Kvetinka may install updates; this opens that switch. */
    fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) = context.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
