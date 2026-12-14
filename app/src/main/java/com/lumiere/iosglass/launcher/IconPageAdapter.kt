package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** Pager pages: optional Today View first, then icon grids. */
class IconPageAdapter(
    private val hasToday: Boolean,
    private val pages: List<List<AppInfo>>,
    private val icons: Map<String, Bitmap>,
    private val cols: Int,
    private val iconPx: Int,
    private val gap: Float,
    private val rowPitch: Float,
    private val topOffset: Float,
    private val unit: Float,
    private val showLabels: Boolean,
    private val host: GridHost,
    private val todayFactory: (Context) -> View
) : RecyclerView.Adapter<IconPageAdapter.VH>() {

    class VH(val v: View) : RecyclerView.ViewHolder(v)

    private val offset get() = if (hasToday) 1 else 0

    override fun getItemViewType(position: Int): Int = if (hasToday && position == 0) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = if (viewType == 0) todayFactory(parent.context)
        else IconGridPage(parent.context, cols, iconPx, gap, rowPitch, topOffset, unit, showLabels, icons, host)
        v.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        PageEffects.reset(holder.v)
        val v = holder.v
        if (v is IconGridPage) v.bind(pages[position - offset])
    }

    override fun getItemCount(): Int = pages.size + offset
}
