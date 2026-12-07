package com.snow.night

import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebViewCompat
import com.snow.night.data.Container
import org.json.JSONArray
import org.json.JSONObject

object Spoof {
    private val PLATFORM = Regex("\\(Linux; Android [^)]*\\)")
    private val CHROME_VERSION = Regex("Chrome/(\\d+)[.\\d]*")
    private val GREASE_CHARS = listOf(" ", "(", ":", "-", ".", "/", ")", ";", "=", "?", "_")
    private val GREASE_VERSIONS = listOf("8", "99", "24")
    private val BRAND_ORDERS = listOf(
        intArrayOf(0, 1, 2), intArrayOf(0, 2, 1), intArrayOf(1, 0, 2),
        intArrayOf(1, 2, 0), intArrayOf(2, 0, 1), intArrayOf(2, 1, 0),
    )

    fun userAgent(base: String, desktop: Boolean): String = base
        .replace(PLATFORM, if (desktop) "(X11; Linux x86_64)" else "(Linux; Android 10; K)")
        .replace(" Version/4.0", "")
        .replace(CHROME_VERSION) { "Chrome/${it.groupValues[1]}.0.0.0" }
        .let { if (desktop) it.replace(" Mobile", "") else it }

    private fun tags(c: Container) = listOf(c.lang, c.lang.substringBefore('-')).distinct()

    fun applyLocale(c: Container) {
        LocaleList.setDefault(LocaleList.forLanguageTags(tags(c).joinToString(",")))
    }

    fun script(context: Context, c: Container, desktop: Boolean, bridge: String): String {
        val opt = JSONObject()
            .put("canvas", c.canvas)
            .put("audio", c.audio)
            .put("rects", c.rects)
            .put("hardware", c.hardware)
            .put("worker", c.worker)
            .put("blockSw", c.blockSw)
            .put("webrtc", c.webrtc)
            .put("dnt", c.dnt)
        val cfg = JSONObject()
            .put("tz", c.timezone)
            .put("langs", JSONArray(tags(c)))
            .put("seed", c.seed)
            .put("desktop", desktop)
            .put("bridge", bridge)
            .put("opt", opt)
        return context.assets.open("spoof.js").bufferedReader().use { it.readText() }
            .replace("__CFG__", cfg.toString())
    }

    fun metadata(context: Context, userAgent: String, desktop: Boolean): UserAgentMetadata {
        val major = CHROME_VERSION.find(userAgent)?.groupValues?.get(1)?.toInt() ?: 0
        val full = WebViewCompat.getCurrentWebViewPackage(context)?.versionName
            ?.substringBefore(' ')
            ?.takeIf { it.startsWith("$major.") }
            ?: "$major.0.0.0"
        val builder = UserAgentMetadata.Builder()
            .setBrandVersionList(brands(major, full))
            .setFullVersion(full)
            .setMobile(!desktop)
        return if (desktop) {
            builder
                .setPlatform("Linux")
                .setPlatformVersion("6.5.0")
                .setModel("")
                .build()
        } else {
            val release = Build.VERSION.RELEASE
            builder
                .setPlatform("Android")
                .setPlatformVersion(if (release.contains('.')) release else "$release.0.0")
                .setModel("K")
                .build()
        }
    }

    private fun brands(major: Int, full: String): List<UserAgentMetadata.BrandVersion> {
        fun item(brand: String, version: String, fullVersion: String) = UserAgentMetadata.BrandVersion.Builder()
            .setBrand(brand)
            .setMajorVersion(version)
            .setFullVersion(fullVersion)
            .build()

        val greaseVersion = GREASE_VERSIONS[major % 3]
        val grease = item(
            "Not${GREASE_CHARS[major % 11]}A${GREASE_CHARS[(major + 1) % 11]}Brand",
            greaseVersion,
            "$greaseVersion.0.0.0",
        )
        val order = BRAND_ORDERS[major % 6]
        val list = arrayOfNulls<UserAgentMetadata.BrandVersion>(3)
        list[order[0]] = grease
        list[order[1]] = item("Chromium", major.toString(), full)
        list[order[2]] = item("Google Chrome", major.toString(), full)
        return list.filterNotNull()
    }
}
