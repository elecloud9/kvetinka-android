package app.kvetinka.sharing

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.kvetinka.KvetinkaApplication
import app.kvetinka.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opens a `.kvetinka` file (from WhatsApp, email, Files…) and adds the recipe to the Inbox. */
class ImportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = sourceUri(intent)
        val app = application as KvetinkaApplication
        lifecycleScope.launch {
            val title = withContext(Dispatchers.IO) {
                val text = uri?.let { runCatching { contentResolver.openInputStream(it)?.use { s -> readLimited(s) } }.getOrNull() }
                val pkg = text?.let(RecipePackage::parse) ?: return@withContext null
                RecipeImporter(this@ImportActivity, app.repository).import(pkg)
                pkg.title
            }
            val msg = if (title != null) "$title added to your Kvetinka inbox" else "This isn't a Kvetinka recipe file"
            Toast.makeText(this@ImportActivity, msg, Toast.LENGTH_LONG).show()
            if (title != null) startActivity(Intent(this@ImportActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        }
    }

    private fun readLimited(s: java.io.InputStream): String? {
        val bytes = s.readNBytesCompat(MAX_BYTES + 1)
        return if (bytes.size > MAX_BYTES) null else bytes.toString(Charsets.UTF_8)
    }

    private fun java.io.InputStream.readNBytesCompat(n: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < n) {
            val r = read(buf, 0, minOf(buf.size, n - total))
            if (r < 0) break
            out.write(buf, 0, r); total += r
        }
        return out.toByteArray()
    }

    private fun sourceUri(i: Intent): Uri? = when (i.action) {
        Intent.ACTION_VIEW -> i.data
        Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) {
            i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        }
        else -> null
    }

    companion object { private const val MAX_BYTES = 20 * 1024 * 1024 }
}
