package app.kvetinka.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.kvetinka.KvetinkaApplication
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backs up everything Kvetinka keeps (recipes, notes, photos, sourdough, settings) into one zip file
 * that Android saves wherever you choose: Google Drive, OneDrive, or the phone. No sign-in inside
 * Kvetinka: the Drive or OneDrive app on the phone does the uploading.
 */
object Backup {
    private const val PREFS = "kvetinka_backup"
    const val FILE_NAME = "kvetinka-backup.zip"
    /** Settings that are never backed up: your private AI key stays on this phone. */
    private val SKIP_PREFS = setOf("helper.xml", "$PREFS.xml")
    private val ROOTS = listOf("databases", "files", "shared_prefs")

    enum class Auto(val label: String, val days: Int) { OFF("Off", 0), DAILY("Daily", 1), WEEKLY("Weekly", 7) }

    var target by mutableStateOf<Uri?>(null); private set
    var targetName by mutableStateOf<String?>(null); private set
    var lastAt by mutableStateOf(0L); private set
    var auto by mutableStateOf(Auto.OFF); private set
    var lastError by mutableStateOf<String?>(null); private set

    fun load(c: Context) {
        val p = prefs(c)
        target = p.getString("uri", null)?.let(Uri::parse)
        targetName = p.getString("name", null)
        lastAt = p.getLong("last", 0L)
        auto = runCatching { Auto.valueOf(p.getString("auto", "OFF")!!) }.getOrDefault(Auto.OFF)
    }

    fun setAuto(c: Context, a: Auto) { auto = a; prefs(c).edit().putString("auto", a.name).apply() }

    /** Remember the file picked in Drive / OneDrive so later backups go to the same place. */
    fun setTarget(c: Context, uri: Uri) {
        runCatching {
            c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        target = uri
        targetName = displayName(c, uri)
        prefs(c).edit().putString("uri", uri.toString()).putString("name", targetName).apply()
    }

    /** Writes the backup to [uri] (or the saved place). Returns null when it worked, or a reason. */
    fun backUp(c: Context, uri: Uri? = target): String? {
        val dest = uri ?: return "Choose where to save the backup first."
        val result = runCatching {
            checkpoint(c)
            val out = runCatching { c.contentResolver.openOutputStream(dest, "wt") }.getOrNull()
                ?: c.contentResolver.openOutputStream(dest, "w")
                ?: error("Couldn't open the backup file")
            ZipOutputStream(out.buffered()).use { zip ->
                val base = c.dataDir
                for (root in ROOTS) {
                    File(base, root).walkTopDown().filter { it.isFile }.forEach { f ->
                        if (root == "shared_prefs" && f.name in SKIP_PREFS) return@forEach
                        zip.putNextEntry(ZipEntry(f.relativeTo(base).path))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
        return if (result.isSuccess) {
            lastAt = System.currentTimeMillis(); lastError = null
            prefs(c).edit().putLong("last", lastAt).apply(); null
        } else {
            val why = result.exceptionOrNull()?.message ?: "unknown problem"
            lastError = why; why
        }
    }

    /** Automatic backup: runs when you leave the app, if one is due. */
    fun backUpIfDue(c: Context) {
        if (auto == Auto.OFF || target == null) return
        if (System.currentTimeMillis() - lastAt < auto.days * 24L * 3600_000L - 3600_000L) return
        backUp(c)
    }

    /** Checks a backup file is Kvetinka's before restoring. */
    fun looksValid(c: Context, uri: Uri): Boolean = runCatching {
        ZipInputStream(c.contentResolver.openInputStream(uri)!!.buffered()).use { z ->
            generateSequence { z.nextEntry }.any { it.name == "databases/kvetinka.db" }
        }
    }.getOrDefault(false)

    /**
     * Replaces everything on this phone with the backup, then restarts Kvetinka.
     * Your AI key and backup settings on this phone are kept.
     */
    fun restore(c: Context, uri: Uri) {
        val app = c.applicationContext as KvetinkaApplication
        app.repository.close()
        val base = c.dataDir.canonicalFile
        File(base, "databases").listFiles()?.filter { it.name.startsWith("kvetinka.db") }?.forEach { it.delete() }
        ZipInputStream(c.contentResolver.openInputStream(uri)!!.buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory || ROOTS.none { e.name.startsWith("$it/") }) continue
                val f = File(base, e.name).canonicalFile
                if (!f.path.startsWith(base.path + File.separator)) continue
                if (f.parentFile?.name == "shared_prefs" && f.name in SKIP_PREFS) continue
                f.parentFile?.mkdirs()
                f.outputStream().use { z.copyTo(it) }
            }
        }
        val launch = c.packageManager.getLaunchIntentForPackage(c.packageName)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        c.startActivity(launch)
        Runtime.getRuntime().exit(0)
    }

    private fun checkpoint(c: Context) {
        val app = c.applicationContext as KvetinkaApplication
        app.repository.checkpoint()
    }

    private fun displayName(c: Context, uri: Uri): String? = runCatching {
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()

    /** Where the backup lives, in plain words: Google Drive, OneDrive or this phone. */
    fun placeName(uri: Uri?): String = when {
        uri == null -> "not set"
        uri.authority?.contains("google.android.apps.docs") == true -> "Google Drive"
        uri.authority?.contains("skydrive") == true || uri.authority?.contains("onedrive", true) == true -> "OneDrive"
        uri.authority?.contains("externalstorage") == true || uri.authority?.contains("downloads") == true -> "this phone"
        else -> uri.authority ?: "chosen app"
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
