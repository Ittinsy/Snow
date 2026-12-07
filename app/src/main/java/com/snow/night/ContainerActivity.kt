package com.snow.night

import android.Manifest
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.snow.night.data.Container
import com.snow.night.data.ContainerStore
import com.snow.night.data.Entry
import com.snow.night.data.EntryFile
import org.json.JSONArray

class ContainerActivity : ComponentActivity() {
    private class Tab(val view: WebView, var desktop: Boolean) {
        var script: ScriptHandler? = null
        var title: String = ""
    }

    private var containerId = -1
    private lateinit var container: Container
    private lateinit var profile: Profile
    private lateinit var profileName: String
    private lateinit var bookmarks: EntryFile
    private lateinit var history: EntryFile
    private lateinit var downloads: EntryFile
    private lateinit var downloader: Downloader
    private lateinit var bar: EditText
    private lateinit var progress: ProgressBar
    private lateinit var content: FrameLayout
    private lateinit var tabsButton: TextView
    private lateinit var findBar: LinearLayout
    private lateinit var findInput: EditText
    private lateinit var findCount: TextView
    private lateinit var current: Tab
    private val translation by lazy { TranslationPopup(this) }
    private val tabs = mutableListOf<Tab>()
    private var cookies: CookieManager? = null
    private var geoRequest: Pair<String, GeolocationPermissions.Callback>? = null
    private var chooser: ValueCallback<Array<Uri>>? = null

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            geoRequest?.let { (origin, callback) -> callback.invoke(origin, result.values.any { it }, false) }
            geoRequest = null
        }

    private val fileChooser =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            chooser?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
            chooser = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        containerId = intent.getIntExtra(ContainerRuntime.EXTRA_ID, -1)
        val store = ContainerStore(applicationContext)
        val loaded = store.get(containerId)
        if (loaded == null) {
            finish()
            return
        }
        if (!Profiles.supported()) {
            Toast.makeText(this, "This WebView version does not support containers", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        container = loaded

        @Suppress("DEPRECATION")
        setTaskDescription(ActivityManager.TaskDescription(container.name))
        ContainerRuntime.register(containerId, this)

        Spoof.applyLocale(container)
        profile = ProfileStore.getInstance().getOrCreateProfile(Profiles.name(container.id))
        profileName = profile.name
        cookies = profile.cookieManager

        val dir = store.dir(containerId)
        bookmarks = EntryFile.of(dir.resolve("bookmarks.json"), 1000)
        history = EntryFile.of(dir.resolve("history.json"), 1000)
        downloads = EntryFile.of(dir.resolve("downloads.json"), 200)
        downloader = Downloader(this, downloads)

        bar = addressBar()
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        content = FrameLayout(this)
        tabsButton = toolbarButton("1") { showTabs() }
        findInput = EditText(this).apply {
            setSingleLine()
            hint = "Find in page"
            doAfterTextChanged { text ->
                val query = text?.toString().orEmpty()
                if (query.isEmpty()) current.view.clearMatches() else current.view.findAllAsync(query)
                if (query.isEmpty()) findCount.text = ""
            }
        }
        findCount = TextView(this).apply { setPadding(dp(6), 0, dp(6), 0) }
        findBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            addView(findInput, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(findCount)
            addView(toolbarButton("Prev") { current.view.findNext(false) })
            addView(toolbarButton("Next") { current.view.findNext(true) })
            addView(toolbarButton("Done") { closeFind() })
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(bar, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(tabsButton)
            addView(toolbarButton("...") { showMenu(it) })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(findBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))
            addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    findBar.visibility == View.VISIBLE -> closeFind()
                    current.view.canGoBack() -> current.view.goBack()
                    tabs.size > 1 -> closeTab(current)
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })

        val first = createTab(false)
        select(first)
        if (container.homepage.isNotBlank()) first.view.loadUrl(withScheme(container.homepage))
    }

    override fun onStop() {
        cookies?.flush()
        super.onStop()
    }

    override fun onDestroy() {
        translation.dismiss()
        release()
        if (::downloader.isInitialized) downloader.shutdown()
        ContainerRuntime.unregister(containerId, this)
        super.onDestroy()
    }

    fun release() {
        val all = tabs.toList()
        tabs.clear()
        all.forEach { destroy(it) }
    }

    private fun destroy(tab: Tab) {
        (tab.view.parent as? ViewGroup)?.removeView(tab.view)
        tab.view.destroy()
    }

    private fun createTab(desktop: Boolean): Tab {
        val view = SelectionWebView(this) { web, done -> translateSelection(web, done) }
        WebViewCompat.setProfile(view, profileName)
        val tab = Tab(view, desktop)
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportMultipleWindows(true)
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }
        view.addJavascriptInterface(downloader.bridge, downloader.bridgeName)
        applyMode(tab)
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme
                return scheme != "http" && scheme != "https"
            }

            override fun doUpdateVisitedHistory(v: WebView, url: String, isReload: Boolean) {
                if (tab === current && !bar.hasFocus()) bar.setText(url)
            }

            override fun onPageFinished(v: WebView, url: String) {
                if (!url.startsWith("http")) return
                if (history.items.firstOrNull()?.url == url) return
                history.add(Entry(v.title.orEmpty().ifBlank { url }, url, System.currentTimeMillis()))
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, newProgress: Int) {
                if (tab !== current) return
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            override fun onReceivedTitle(v: WebView, title: String?) {
                tab.title = title.orEmpty()
            }

            override fun onCreateWindow(v: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                val child = createTab(tab.desktop)
                val transport = resultMsg.obj as WebView.WebViewTransport
                transport.webView = child.view
                resultMsg.sendToTarget()
                select(child)
                return true
            }

            override fun onCloseWindow(window: WebView) {
                tabs.firstOrNull { it.view === window }?.let { closeTab(it) }
            }

            override fun onShowFileChooser(
                v: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: WebChromeClient.FileChooserParams,
            ): Boolean {
                chooser?.onReceiveValue(null)
                chooser = callback
                return try {
                    fileChooser.launch(params.createIntent())
                    true
                } catch (e: ActivityNotFoundException) {
                    chooser = null
                    false
                }
            }

            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
                askLocation(container, origin, callback)
            }
        }
        view.setDownloadListener { url, userAgent, disposition, mime, _ ->
            val type = mime.orEmpty().ifBlank { "application/octet-stream" }
            when {
                url.startsWith("blob:") -> downloader.blob(view, url, disposition.orEmpty(), type)
                url.startsWith("data:") -> downloader.data(url, disposition.orEmpty(), type)
                else -> downloader.start(
                    url,
                    userAgent.orEmpty(),
                    disposition.orEmpty(),
                    type,
                    view.url.orEmpty(),
                    cookies?.getCookie(url).orEmpty(),
                )
            }
        }
        view.setFindListener { ordinal, total, _ ->
            if (tab === current) findCount.text = if (total == 0) "0/0" else "${ordinal + 1}/$total"
        }
        tabs.add(tab)
        return tab
    }

    private fun applyMode(tab: Tab) {
        val view = tab.view
        val agent = Spoof.userAgent(WebSettings.getDefaultUserAgent(this), tab.desktop)
        view.settings.apply {
            userAgentString = agent
            useWideViewPort = tab.desktop
            loadWithOverviewMode = tab.desktop
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            WebSettingsCompat.setUserAgentMetadata(view.settings, Spoof.metadata(this, agent, tab.desktop))
        }
        tab.script?.remove()
        tab.script = WebViewCompat.addDocumentStartJavaScript(view, Spoof.script(this, container, tab.desktop, downloader.bridgeName), setOf("*"))
    }

    private fun select(tab: Tab) {
        if (::current.isInitialized) closeFind()
        current = tab
        content.removeAllViews()
        (tab.view.parent as? ViewGroup)?.removeView(tab.view)
        content.addView(tab.view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        bar.setText(tab.view.url.orEmpty())
        progress.visibility = View.GONE
        tabsButton.text = tabs.size.toString()
    }

    private fun closeTab(tab: Tab) {
        val index = tabs.indexOf(tab)
        tabs.remove(tab)
        if (tabs.isEmpty()) {
            destroy(tab)
            finish()
            return
        }
        if (tab === current) select(tabs[(index - 1).coerceAtLeast(0)]) else tabsButton.text = tabs.size.toString()
        destroy(tab)
    }

    private fun newTab() {
        val tab = createTab(current.desktop)
        select(tab)
        if (container.homepage.isNotBlank()) tab.view.loadUrl(withScheme(container.homepage))
    }

    private fun openInCurrent(url: String) {
        current.view.loadUrl(url)
    }

    private fun showTabs() {
        val rows = tabs.map { tab ->
            val url = tab.view.url.orEmpty()
            Row(
                title = tab.title.ifBlank { url.ifBlank { "New tab" } },
                sub = url,
                onClick = { select(tab) },
                onDelete = { closeTab(tab) },
                canDelete = { tabs.size > 1 },
            )
        }.toMutableList()
        RowDialog.show(this, "Tabs", rows, "New tab") { newTab() }
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        val menu = popup.menu
        val url = current.view.url.orEmpty()
        val marked = bookmarks.items.firstOrNull { it.url == url }
        menu.add(0, MENU_RELOAD, 0, "Reload")
        menu.add(0, MENU_BOOKMARK, 1, if (marked != null) "Remove bookmark" else "Add bookmark").isEnabled = url.startsWith("http")
        menu.add(0, MENU_BOOKMARKS, 2, "Bookmarks")
        menu.add(0, MENU_HISTORY, 3, "History")
        menu.add(0, MENU_DOWNLOADS, 4, "Downloads")
        menu.add(0, MENU_DESKTOP, 5, "Desktop site").apply {
            isCheckable = true
            isChecked = current.desktop
        }
        menu.add(0, MENU_FIND, 6, "Find in page")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_RELOAD -> current.view.reload()
                MENU_BOOKMARK -> toggleBookmark(url, marked)
                MENU_BOOKMARKS -> showBookmarks()
                MENU_HISTORY -> showHistory()
                MENU_DOWNLOADS -> showDownloads()
                MENU_DESKTOP -> toggleDesktop()
                MENU_FIND -> openFind()
            }
            true
        }
        popup.show()
    }

    private fun toggleBookmark(url: String, marked: Entry?) {
        if (marked != null) {
            bookmarks.remove(marked)
        } else {
            bookmarks.add(Entry(current.title.ifBlank { url }, url, System.currentTimeMillis()))
        }
    }

    private fun toggleDesktop() {
        current.desktop = !current.desktop
        applyMode(current)
        current.view.reload()
    }

    private fun showBookmarks() {
        val rows = bookmarks.items.map { e ->
            Row(e.title, e.url, { openInCurrent(e.url) }, { bookmarks.remove(e) }, copy = e.url)
        }.toMutableList()
        RowDialog.show(this, "Bookmarks", rows)
    }

    private fun showHistory() {
        val rows = history.items.map { e ->
            Row(e.title, e.url, { openInCurrent(e.url) }, { history.remove(e) }, copy = e.url)
        }.toMutableList()
        RowDialog.show(this, "History", rows, "Clear", "Destroy", { confirmDestroy() }) { history.clear() }
    }

    private fun confirmDestroy() {
        AlertDialog.Builder(this)
            .setMessage("Clear cookies, site data, cache, history and downloads list? Bookmarks are kept.")
            .setPositiveButton("Clear") { _, _ -> destroyData() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun destroyData() {
        history.clear()
        downloads.clear()
        cookies?.removeAllCookies(null)
        cookies?.flush()
        profile.webStorage.deleteAllData()
        profile.geolocationPermissions.clearAll()
        tabs.forEach {
            it.view.clearCache(true)
            it.view.clearFormData()
            it.view.clearHistory()
        }
    }

    private fun showDownloads() {
        val rows = downloads.items.map { e ->
            val status = when (e.state) {
                Entry.DONE -> "Done"
                Entry.FAILED -> "Failed"
                else -> "Downloading"
            }
            Row(e.title, "$status  ${e.url}", if (e.state == Entry.DONE) ({ openDownload(e) }) else null, { downloads.remove(e) })
        }.toMutableList()
        RowDialog.show(this, "Downloads", rows, "Clear") { downloads.clear() }
    }

    private fun openDownload(entry: Entry) {
        val uri = Uri.parse(entry.uri)
        val type = contentResolver.getType(uri)
        if (type == null) {
            Toast.makeText(this, "File not found", Toast.LENGTH_SHORT).show()
            return
        }
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(view)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun translateSelection(view: WebView, done: () -> Unit) {
        view.evaluateJavascript(SELECTION_SCRIPT) { raw ->
            done()
            if (raw == null || raw == "null") return@evaluateJavascript
            val parts = runCatching { JSONArray(raw) }.getOrNull() ?: return@evaluateJavascript
            val text = parts.optString(0).trim()
            if (text.isEmpty()) return@evaluateJavascript
            val rect = if (parts.length() >= 5) {
                val scale = (view.scale.takeIf { it > 0f } ?: resources.displayMetrics.density).toDouble()
                RectF(
                    (parts.optDouble(1) * scale).toFloat(),
                    (parts.optDouble(2) * scale).toFloat(),
                    (parts.optDouble(3) * scale).toFloat(),
                    (parts.optDouble(4) * scale).toFloat(),
                )
            } else {
                null
            }
            Dictionary.lookup(this, text) { hits ->
                if (!isFinishing && !isDestroyed) translation.show(view, rect, hits)
            }
        }
    }

    private fun openFind() {
        findBar.visibility = View.VISIBLE
        findInput.requestFocus()
        getSystemService(InputMethodManager::class.java).showSoftInput(findInput, 0)
    }

    private fun closeFind() {
        if (findBar.visibility != View.VISIBLE) return
        current.view.clearMatches()
        findInput.setText("")
        findBar.visibility = View.GONE
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(findInput.windowToken, 0)
    }

    private fun toolbarButton(label: String, onClick: (View) -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(Color.BLACK)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        setOnClickListener { onClick(it) }
    }

    private fun addressBar(): EditText = EditText(this).apply {
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        hint = "Address"
        setPadding(dp(12), dp(10), dp(12), dp(10))
        setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                current.view.loadUrl(withScheme(v.text.toString()))
                v.clearFocus()
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0)
                true
            } else {
                false
            }
        }
    }

    private fun askLocation(container: Container, origin: String, callback: GeolocationPermissions.Callback) {
        if (container.geo != "ask") {
            callback.invoke(origin, false, false)
            return
        }
        AlertDialog.Builder(this)
            .setMessage("$origin wants to know your location")
            .setPositiveButton("Allow") { _, _ -> grantLocation(origin, callback) }
            .setNegativeButton("Block") { _, _ -> callback.invoke(origin, false, false) }
            .setOnCancelListener { callback.invoke(origin, false, false) }
            .show()
    }

    private fun grantLocation(origin: String, callback: GeolocationPermissions.Callback) {
        val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (permissions.any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            callback.invoke(origin, true, false)
        } else {
            geoRequest = origin to callback
            locationPermission.launch(permissions)
        }
    }

    private fun withScheme(input: String): String {
        val text = input.trim()
        return if (text.startsWith("http://") || text.startsWith("https://")) text else "https://$text"
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val MENU_RELOAD = 1
        private const val MENU_BOOKMARK = 2
        private const val MENU_BOOKMARKS = 3
        private const val MENU_HISTORY = 4
        private const val MENU_DOWNLOADS = 5
        private const val MENU_DESKTOP = 6
        private const val MENU_FIND = 7
        private const val SELECTION_SCRIPT =
            "(function(){function pick(w,x,y){var s=w.getSelection();var t=String(s);if(!t)return null;" +
                "var o=[t];if(s.rangeCount){var b=s.getRangeAt(0).getBoundingClientRect();" +
                "o.push(b.left+x,b.top+y,b.right+x,b.bottom+y)}return o}" +
                "var m=pick(window,0,0);if(m)return m;" +
                "try{var f=document.activeElement;if(f&&f.contentWindow){var r=f.getBoundingClientRect();" +
                "return pick(f.contentWindow,r.left,r.top)}}catch(e){}return null})()"
    }
}
