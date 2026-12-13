package com.lumiere.iosglass.launcher

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

class IconPageAdapter(
    private val pages: List<List<AppInfo>>,
    private val icons: Map<String, Bitmap>,
    private val cols: Int,
    private val iconPx: Int,
    private val gap: Float,
    private val rowPitch: Float,
    private val unit: Float,
    private val onLaunch: (AppInfo, View) -> Unit
) : RecyclerView.Adapter<IconPageAdapter.VH>() {

    class VH(val page: IconGridPage) : RecyclerView.ViewHolder(page)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val page = IconGridPage(parent.context, cols, iconPx, gap, rowPitch, unit, icons, onLaunch)
        page.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        return VH(page)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.page.bind(pages[position])

    override fun getItemCount(): Int = pages.size
}
