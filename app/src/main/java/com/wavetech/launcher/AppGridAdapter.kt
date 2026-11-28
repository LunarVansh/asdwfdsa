package com.wavetech.launcher

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Adapter for the app drawer grid: rounded glass icon tile + label. */
class AppGridAdapter(private val context: Context) : BaseAdapter() {

    private class Holder(val icon: ImageView, val label: TextView)

    private var items: List<AppInfo> = emptyList()
    private var palette: Palette = WaveTheme.palette(false, 0)

    fun setPalette(p: Palette) {
        palette = p
        notifyDataSetChanged()
    }

    fun submit(list: List<AppInfo>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): AppInfo = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val holder: Holder
        val view: View
        if (convertView == null) {
            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, context.dp(8), 0, context.dp(8))
            }
            val icon = ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(context.dp(8), context.dp(8), context.dp(8), context.dp(8))
            }
            root.addView(icon, LinearLayout.LayoutParams(context.dp(58), context.dp(58)))
            val label = TextView(context).apply {
                textSize = 11f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(context.dp(2), 0, context.dp(2), 0)
            }
            root.addView(
                label,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = context.dp(6) }
            )
            holder = Holder(icon, label)
            root.tag = holder
            view = root
        } else {
            view = convertView
            holder = convertView.tag as Holder
        }

        val app = items[position]
        holder.icon.setImageDrawable(app.newIcon())
        holder.icon.background = WaveTheme.glass(context, palette, 16)
        holder.icon.contentDescription = null
        holder.label.text = app.label
        holder.label.setTextColor(palette.text)
        return view
    }
}
