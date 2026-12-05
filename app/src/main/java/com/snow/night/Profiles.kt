package com.snow.night

import android.content.Context
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import com.snow.night.data.ContainerStore

object Profiles {
    private val REQUIRED = listOf(
        WebViewFeature.MULTI_PROFILE,
        WebViewFeature.DOCUMENT_START_SCRIPT,
    )

    private val OWNED = Regex("c\\d+")

    fun name(id: Int) = "c$id"

    fun supported() = REQUIRED.all { WebViewFeature.isFeatureSupported(it) }

    fun purge(context: Context): Boolean {
        if (!supported()) return true
        val live = ContainerStore(context).ids().map { name(it) }.toSet()
        val stale = ProfileStore.getInstance().allProfileNames.filter { OWNED.matches(it) && it !in live }
        return stale.filterNot { tryDelete(it) }.isEmpty()
    }

    fun cleanup(context: Context) {
        if (!purge(context)) CleanupService.schedule(context)
    }

    private fun tryDelete(name: String) = try {
        ProfileStore.getInstance().deleteProfile(name)
        true
    } catch (e: IllegalStateException) {
        false
    }
}
