package com.snow.night

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import com.snow.night.data.Entry
import com.snow.night.data.EntryFile
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import org.json.JSONObject

class Downloader(context: Context, private val records: EntryFile) {
    private class Blob(val entry: Entry, var name: String, var mime: String) {
        var uri: Uri? = null
        var out: OutputStream? = null
    }

    private class Saved(val uri: Uri, val name: String)

    private val app = context.applicationContext
    private val pool = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val blobs = ConcurrentHashMap<String, Blob>()
    private val hints = ConcurrentHashMap<String, String>()
    private val random = SecureRandom()

    val bridgeName = "x" + java.lang.Long.toHexString(random.nextLong())
    val bridge = Bridge()

    inner class Bridge {
        @JavascriptInterface
        fun hint(key: String, name: String) {
            if (hints.size > 64) hints.clear()
            hints[key] = name
        }

        @JavascriptInterface
        fun kind(id: String, type: String) {
            val blob = blobs[id] ?: return
            val declared = type.substringBefore(';').trim()
            if (declared.isEmpty() || !FileNames.isGeneric(blob.mime)) return
            blob.mime = declared
            blob.name = FileNames.ensureExtension(blob.name, declared)
        }

        @JavascriptInterface
        fun chunk(id: String, data: String) {
            val blob = blobs[id] ?: return
            try {
                if (blob.out == null) {
                    val uri = create(blob.name, blob.mime)
                    blob.uri = uri
                    blob.out = app.contentResolver.openOutputStream(uri) ?: throw IOException("open")
                }
                blob.out?.write(Base64.decode(data, Base64.DEFAULT))
            } catch (e: Exception) {
                fail(id)
            }
        }

        @JavascriptInterface
        fun end(id: String) {
            val blob = blobs.remove(id) ?: return
            val uri = try {
                if (blob.out == null) {
                    val created = create(blob.name, blob.mime)
                    blob.uri = created
                    blob.out = app.contentResolver.openOutputStream(created) ?: throw IOException("open")
                }
                blob.out?.close()
                blob.uri?.also { publish(it) }
            } catch (e: Exception) {
                blob.uri?.let { discard(it) }
                null
            }
            finish(blob.entry, uri, blob.name)
        }

        @JavascriptInterface
        fun fail(id: String) {
            val blob = blobs.remove(id) ?: return
            runCatching { blob.out?.close() }
            blob.uri?.let { discard(it) }
            finish(blob.entry, null, blob.name)
        }
    }

    fun start(url: String, userAgent: String, disposition: String, mime: String, referer: String, cookie: String) {
        val hint = takeHint(url)
        val name = FileNames.resolve(hint, disposition, url, mime)
        val entry = Entry(name, url, System.currentTimeMillis(), state = Entry.RUNNING)
        records.add(entry)
        pool.execute {
            val saved = try {
                fetch(hint, disposition, url, userAgent, mime, referer, cookie)
            } catch (e: Exception) {
                null
            }
            finish(entry, saved?.uri, saved?.name ?: name)
        }
    }

    fun data(url: String, disposition: String, mime: String) {
        val head = url.substringBefore(',')
        val payload = url.substringAfter(',')
        val type = head.removePrefix("data:").substringBefore(';').ifBlank { mime }
        val name = FileNames.resolve(takeHint(url), disposition, null, type)
        val entry = Entry(name, "data:" + type, System.currentTimeMillis(), state = Entry.RUNNING)
        records.add(entry)
        pool.execute {
            val uri = try {
                val bytes = if (head.endsWith(";base64")) Base64.decode(payload, Base64.DEFAULT) else Uri.decode(payload).toByteArray()
                store(name, FileNames.mimeFor(name, type)) { it.write(bytes) }
            } catch (e: Exception) {
                null
            }
            finish(entry, uri, name)
        }
    }

    fun blob(view: WebView, url: String, disposition: String, mime: String) {
        val name = FileNames.resolve(takeHint(url), disposition, null, mime)
        val entry = Entry(name, url, System.currentTimeMillis(), state = Entry.RUNNING)
        records.add(entry)
        val id = java.lang.Long.toHexString(random.nextLong())
        blobs[id] = Blob(entry, name, FileNames.mimeFor(name, mime))
        view.evaluateJavascript(
            "(async function(i,u){var n=window['$bridgeName'];try{var b=await(await fetch(u)).blob();n.kind(i,b.type||'');var s=1048576;" +
                "for(var o=0;o<b.size;o+=s){var d=await new Promise(function(a,r){var f=new FileReader();" +
                "f.onload=function(){a(f.result.split(',')[1])};f.onerror=r;f.readAsDataURL(b.slice(o,o+s))});n.chunk(i,d)}" +
                "n.end(i)}catch(e){n.fail(i)}})(${JSONObject.quote(id)},${JSONObject.quote(url)})",
            null,
        )
    }

    fun shutdown() {
        pool.shutdown()
    }

    private fun keyOf(url: String) = if (url.startsWith("data:")) "data:" + url.length + ":" + url.hashCode() else url

    private fun takeHint(url: String): String? = hints.remove(keyOf(url))?.takeIf { it.isNotBlank() }

    private fun finish(entry: Entry, uri: Uri?, name: String) {
        main.post {
            entry.title = name
            if (uri != null) entry.uri = uri.toString()
            entry.state = if (uri != null) Entry.DONE else Entry.FAILED
            records.save()
            Toast.makeText(
                app,
                if (uri != null) "Saved to Downloads: $name" else "Download failed: $name",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun create(name: String, mime: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        return app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("insert")
    }

    private fun publish(uri: Uri) {
        val values = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        app.contentResolver.update(uri, values, null, null)
    }

    private fun discard(uri: Uri) {
        app.contentResolver.delete(uri, null, null)
    }

    private fun store(name: String, mime: String, write: (OutputStream) -> Unit): Uri {
        val uri = create(name, mime)
        try {
            val out = app.contentResolver.openOutputStream(uri) ?: throw IOException("open")
            out.use(write)
            publish(uri)
        } catch (e: Exception) {
            discard(uri)
            throw e
        }
        return uri
    }

    private fun fetch(
        hint: String?,
        disposition: String,
        url: String,
        userAgent: String,
        mime: String,
        referer: String,
        cookie: String,
    ): Saved {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        conn.setRequestProperty("User-Agent", userAgent)
        if (referer.isNotEmpty()) conn.setRequestProperty("Referer", referer)
        if (cookie.isNotEmpty()) conn.setRequestProperty("Cookie", cookie)
        try {
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            val served = conn.contentType.orEmpty().substringBefore(';').trim()
            val type = if (FileNames.isGeneric(mime) && served.isNotEmpty()) served else mime
            val header = conn.getHeaderField("Content-Disposition")
            val name = FileNames.resolve(hint, header ?: disposition, conn.url.toString(), type)
            val uri = store(name, FileNames.mimeFor(name, type)) { sink -> conn.inputStream.use { it.copyTo(sink) } }
            return Saved(uri, name)
        } finally {
            conn.disconnect()
        }
    }
}
