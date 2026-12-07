package com.snow.night

import android.net.Uri
import android.webkit.MimeTypeMap
import java.net.URLDecoder

object FileNames {
    private val EXTENDED = Regex("(?:^|;)\\s*filename\\*\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE)
    private val PLAIN = Regex("(?:^|;)\\s*filename\\s*=\\s*(\"(?:[^\"\\\\]|\\\\.)*\"|[^;]*)", RegexOption.IGNORE_CASE)
    private val ESCAPED = Regex("\\\\(.)")
    private val PERCENT = Regex("%[0-9A-Fa-f]{2}")
    private val FORBIDDEN = Regex("[\\\\/:*?\"<>|\\u0000-\\u001f\\u007f]")
    private val GENERIC = setOf(
        "",
        "application/octet-stream",
        "binary/octet-stream",
        "application/force-download",
        "application/unknown",
    )
    private const val MAX_BYTES = 200

    fun isGeneric(mime: String) = normalize(mime) in GENERIC

    fun resolve(hint: String?, disposition: String?, url: String?, mime: String): String {
        val raw = fromDisposition(disposition)
            ?: hint?.takeIf { it.isNotBlank() }
            ?: url?.let { fromUrl(it) }
            ?: "download"
        return ensureExtension(sanitize(raw), mime)
    }

    fun mimeFor(name: String, mime: String): String {
        if (!isGeneric(mime)) return mime
        val ext = extensionOf(name).lowercase()
        val found = if (ext.isEmpty()) null else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        return found ?: "application/octet-stream"
    }

    fun ensureExtension(name: String, mime: String): String {
        val ext = extensionOf(name)
        if (ext.isNotEmpty() && ext.length <= 10) return name
        val type = normalize(mime)
        if (type in GENERIC) return name
        val added = MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: return name
        return "$name.$added"
    }

    private fun sanitize(name: String): String {
        val cleaned = FORBIDDEN.replace(name.trim(), "_").trim().trim('.').trim()
        val limited = limit(cleaned)
        return if (limited.isBlank()) "download" else limited
    }

    private fun fromDisposition(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val text = repair(value)
        EXTENDED.find(text)?.let { match ->
            val decoded = decodeExtended(match.groupValues[1].trim())
            if (!decoded.isNullOrBlank()) return decoded
        }
        PLAIN.find(text)?.let { match ->
            var found = match.groupValues[1].trim()
            if (found.length >= 2 && found.startsWith("\"") && found.endsWith("\"")) {
                found = ESCAPED.replace(found.substring(1, found.length - 1), "$1")
            }
            if (PERCENT.containsMatchIn(found)) found = percentDecode(found, "UTF-8") ?: found
            return found.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun fromUrl(url: String): String? {
        if (url.startsWith("data:") || url.startsWith("blob:")) return null
        return try {
            Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeExtended(raw: String): String? {
        val value = raw.trim('"')
        val first = value.indexOf('\'')
        val second = if (first >= 0) value.indexOf('\'', first + 1) else -1
        if (first < 0 || second < 0) return percentDecode(value, "UTF-8")
        val charset = value.substring(0, first).ifBlank { "UTF-8" }
        return percentDecode(value.substring(second + 1), charset)
    }

    private fun percentDecode(text: String, charset: String): String? = try {
        URLDecoder.decode(text.replace("+", "%2B"), charset)
    } catch (e: Exception) {
        null
    }

    private fun repair(text: String): String {
        if (text.all { it.code < 0x80 } || text.any { it.code > 0xFF }) return text
        val fixed = String(text.toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8)
        return if (fixed.contains('\uFFFD')) text else fixed
    }

    private fun limit(text: String): String {
        if (text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) return text
        val ext = extensionOf(text)
        val tail = if (ext.isEmpty() || ext.length > 10) "" else ".$ext"
        var base = text.substring(0, text.length - tail.length)
        while (base.isNotEmpty() && (base + tail).toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            base = base.dropLast(1)
        }
        return base + tail
    }

    private fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0 || dot == name.length - 1) "" else name.substring(dot + 1)
    }

    private fun normalize(mime: String) = mime.substringBefore(';').trim().lowercase()
}
