package com.snow.night

import android.content.Context
import android.graphics.Rect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebView

class SelectionWebView(context: Context, private val onTranslate: (WebView, () -> Unit) -> Unit) : WebView(context) {
    override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? {
        if (callback is ActionMode.Callback2) return super.startActionMode(Translating(callback), type)
        return super.startActionMode(callback, type)
    }

    private inner class Translating(private val base: ActionMode.Callback2) : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            val created = base.onCreateActionMode(mode, menu)
            addItem(menu)
            return created
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
            val prepared = base.onPrepareActionMode(mode, menu)
            addItem(menu)
            return prepared
        }

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            if (item.itemId != TRANSLATE_ID) return base.onActionItemClicked(mode, item)
            onTranslate(this@SelectionWebView) { mode.finish() }
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) {
            base.onDestroyActionMode(mode)
        }

        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            base.onGetContentRect(mode, view, outRect)
        }

        private fun addItem(menu: Menu) {
            if (menu.findItem(TRANSLATE_ID) == null) menu.add(Menu.NONE, TRANSLATE_ID, 0, "Translate")
        }
    }

    private companion object {
        const val TRANSLATE_ID = 0x7a11
    }
}
