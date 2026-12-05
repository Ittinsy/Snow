package com.snow.night

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.snow.night.data.Container

object Shortcut {
    private fun idOf(id: Int) = "container-$id"

    fun pin(context: Context, c: Container) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            Toast.makeText(context, "This launcher does not support pinned shortcuts", Toast.LENGTH_SHORT).show()
            return
        }
        val info = ShortcutInfoCompat.Builder(context, idOf(c.id))
            .setShortLabel(c.name)
            .setIcon(icon(context, c))
            .setIntent(ContainerRuntime.intent(context, c))
            .build()
        ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    fun disable(context: Context, id: Int) {
        ShortcutManagerCompat.disableShortcuts(context, listOf(idOf(id)), "This container was deleted")
    }

    private fun icon(context: Context, c: Container): IconCompat {
        val size = 432
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        for (res in intArrayOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
            ContextCompat.getDrawable(context, res)?.apply {
                setBounds(0, 0, size, size)
                draw(canvas)
            }
        }
        val cx = 286f
        val cy = 146f
        val r = 36f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2F86D6")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, ring)
        val label = c.slot.toString()
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2F86D6")
            textSize = when (label.length) {
                1 -> r * 1.15f
                2 -> r * 0.95f
                else -> r * 0.75f
            }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(label, cx, cy - (text.descent() + text.ascent()) / 2f, text)
        return IconCompat.createWithAdaptiveBitmap(bitmap)
    }
}
