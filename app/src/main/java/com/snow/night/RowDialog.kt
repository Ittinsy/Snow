package com.snow.night

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class Row(
    val title: String,
    val sub: String,
    val onClick: (() -> Unit)?,
    val onDelete: (() -> Unit)?,
    val canDelete: () -> Boolean = { true },
    val copy: String? = null,
)

object RowDialog {
    fun show(
        activity: Activity,
        title: String,
        rows: MutableList<Row>,
        actionLabel: String? = null,
        action: () -> Unit = {},
        neutralLabel: String? = null,
        neutral: () -> Unit = {},
    ) {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        var dialog: AlertDialog? = null
        val rowAdapter = object : BaseAdapter() {
            override fun getCount() = rows.size

            override fun getItem(position: Int) = rows[position]

            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = rows[position]
                val name = TextView(activity).apply {
                    text = row.title
                    textSize = 15f
                    setTextColor(Color.BLACK)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                val detail = TextView(activity).apply {
                    text = row.sub
                    textSize = 12f
                    setTextColor(Color.GRAY)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                val texts = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(name)
                    addView(detail)
                }
                val remove = TextView(activity).apply {
                    text = "x"
                    textSize = 18f
                    gravity = Gravity.CENTER
                    setTextColor(Color.GRAY)
                    setPadding(dp(14), dp(6), dp(14), dp(6))
                    visibility = if (row.onDelete != null && row.canDelete()) View.VISIBLE else View.GONE
                    setOnClickListener {
                        row.onDelete?.invoke()
                        rows.remove(row)
                        notifyDataSetChanged()
                    }
                }
                return LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16), dp(8), dp(4), dp(8))
                    addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    addView(remove)
                    setOnClickListener {
                        dialog?.dismiss()
                        row.onClick?.invoke()
                    }
                    row.copy?.let { text ->
                        setOnLongClickListener {
                            activity.getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("url", text))
                            Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
                            true
                        }
                    }
                }
            }
        }
        val list = ListView(activity).apply { adapter = rowAdapter }
        val builder = AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(list)
            .setNegativeButton("Close", null)
        if (actionLabel != null) builder.setPositiveButton(actionLabel) { _, _ -> action() }
        if (neutralLabel != null) builder.setNeutralButton(neutralLabel) { _, _ -> neutral() }
        dialog = builder.show()
    }
}
