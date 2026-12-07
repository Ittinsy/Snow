package com.snow.night

import android.content.Context
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.PopupWindow
import android.widget.TextView

class TranslationPopup(private val context: Context) {
    private var popup: PopupWindow? = null

    fun show(anchor: View, rect: RectF?, hits: List<Dictionary.Hit>?) {
        dismiss()
        if (anchor.width <= 0 || anchor.windowToken == null) return
        val density = context.resources.displayMetrics.density
        val margin = (8 * density).toInt()
        val gap = (6 * density).toInt()
        val pad = (12 * density).toInt()
        val body = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(pad, pad * 2 / 3, pad, pad * 2 / 3)
            text = content(hits)
            background = GradientDrawable().apply {
                setColor(0xF2262626.toInt())
                cornerRadius = 10 * density
            }
        }
        val maxWidth = (anchor.width * 0.8f).toInt()
        body.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(anchor.height, View.MeasureSpec.AT_MOST),
        )
        val width = body.measuredWidth
        val height = body.measuredHeight
        val box = rect ?: RectF(
            anchor.width / 2f,
            anchor.height / 2f,
            anchor.width / 2f,
            anchor.height / 2f,
        )
        val x = (box.centerX() - width / 2f).toInt().coerceIn(margin, maxOf(margin, anchor.width - width - margin))
        val below = box.bottom.toInt() + gap
        val above = box.top.toInt() - gap - height
        val wanted = if (below + height <= anchor.height - margin || above < margin) below else above
        val y = wanted.coerceIn(margin, maxOf(margin, anchor.height - height - margin))
        val place = IntArray(2)
        anchor.getLocationInWindow(place)
        val window = PopupWindow(body, width, height, true)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.isOutsideTouchable = true
        window.elevation = 8 * density
        window.setOnDismissListener { if (popup === window) popup = null }
        popup = window
        window.showAtLocation(anchor, Gravity.TOP or Gravity.START, place[0] + x, place[1] + y)
    }

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }

    private fun content(hits: List<Dictionary.Hit>?): CharSequence {
        if (hits == null) return "Dictionary unavailable"
        if (hits.isEmpty()) return "No entry found"
        val out = SpannableStringBuilder()
        hits.forEachIndexed { index, hit ->
            if (index > 0) out.append("\n\n")
            val start = out.length
            out.append(hit.word)
            out.setSpan(StyleSpan(Typeface.BOLD), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (hit.note.isNotEmpty()) out.append("  (").append(hit.note).append(")")
            out.append("\n").append(hit.meaning)
        }
        return out
    }
}
