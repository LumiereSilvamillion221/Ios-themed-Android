package com.lumiere.iosglass.today

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.text.Editable
import android.text.TextWatcher
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.lumiere.iosglass.R
import com.lumiere.iosglass.design.Cfg
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.Keys
import com.lumiere.iosglass.design.Prefs
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.glass.GlassView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The page to the left of the home screen: search plus glass widgets (clock, battery, storage, notes). */
class TodayPage(
    context: Context,
    private val cfg: Cfg,
    private val unit: Float,
    private val pageWidth: Int,
    private val insetTop: Int,
    private val insetBottom: Int,
    private val onSearch: () -> Unit
) : FrameLayout(context) {

    private companion object { const val MATCH = -1 }

    private var timeTv: TextView? = null
    private var dateTv: TextView? = null
    private var batRing: RingView? = null
    private var batPct: TextView? = null
    private var batState: TextView? = null
    private var storBar: BarView? = null
    private var storFree: TextView? = null
    private var storUsed: TextView? = null

    private val tickReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { updateClock() }
    }
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { updateBattery(i, true) }
    }

    init {
        val scroll = ScrollView(context).apply {
            overScrollMode = OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }
        val side = (16 * unit).toInt()
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, insetTop + (14 * unit).toInt(), side, insetBottom + (40 * unit).toInt())
        }
        scroll.addView(col, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val gapPx = (12 * unit).toInt()
        val small = ((pageWidth - 2 * side - gapPx) / 2)

        col.addView(searchBar(), lp(MATCH, (46 * unit).toInt(), bottom = gapPx))

        if (cfg.wClock) col.addView(clockWidget(), lp(MATCH, (128 * unit).toInt(), bottom = gapPx))

        if (cfg.wBattery || cfg.wStorage) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            if (cfg.wBattery) row.addView(batteryWidget(), LinearLayout.LayoutParams(small, small).apply {
                if (cfg.wStorage) rightMargin = gapPx
            })
            if (cfg.wStorage) row.addView(storageWidget(), LinearLayout.LayoutParams(small, small))
            col.addView(row, lp(MATCH, small, bottom = gapPx))
        }

        if (cfg.wNotes) col.addView(notesWidget(), lp(MATCH, (160 * unit).toInt(), bottom = gapPx))
    }

    private fun lp(w: Int, h: Int, bottom: Int) = LinearLayout.LayoutParams(w, h).apply { bottomMargin = bottom }

    private fun card(): GlassView = GlassView(context).apply { cornerPt = 24f }

    // ------------------------------------------------------------ widgets

    private fun searchBar(): View {
        val g = GlassView(context).apply { capsule = true }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((18 * unit).toInt(), 0, (18 * unit).toInt(), 0)
        }
        row.addView(ImageView(context).apply { setImageResource(R.drawable.ic_search); alpha = 0.7f },
            LinearLayout.LayoutParams((18 * unit).toInt(), (18 * unit).toInt()))
        row.addView(TextView(context).apply {
            text = "Search"
            iosText(17f, 400, color = IosTokens.TEXT_SECONDARY)
            setPadding((10 * unit).toInt(), 0, 0, 0)
        })
        g.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        g.setOnClickListener { onSearch() }
        g.installPressSpring(0.98f)
        return g
    }

    private fun clockWidget(): View {
        val g = card()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((20 * unit).toInt(), 0, (20 * unit).toInt(), 0)
        }
        timeTv = TextView(context).apply { iosText(54f, 700, tracking = -0.02f) }
        dateTv = TextView(context).apply { iosText(17f, 500, color = IosTokens.TEXT_SECONDARY) }
        box.addView(timeTv)
        box.addView(dateTv)
        g.addView(box, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        updateClock()
        return g
    }

    private fun batteryWidget(): View {
        val g = card()
        val box = FrameLayout(context)
        val ringSize = (92 * unit).toInt()
        batRing = RingView(context, 9f * unit)
        box.addView(batRing, LayoutParams(ringSize, ringSize).apply { gravity = Gravity.CENTER; bottomMargin = (10 * unit).toInt() })
        batPct = TextView(context).apply { iosText(24f, 700) }
        box.addView(batPct, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER; bottomMargin = (10 * unit).toInt()
        })
        batState = TextView(context).apply { iosText(13f, 500, color = IosTokens.TEXT_SECONDARY) }
        box.addView(batState, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bottomMargin = (12 * unit).toInt()
        })
        g.addView(box, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return g
    }

    private fun storageWidget(): View {
        val g = card()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setPadding((18 * unit).toInt(), (16 * unit).toInt(), (18 * unit).toInt(), (18 * unit).toInt())
        }
        box.addView(TextView(context).apply {
            text = "Storage"
            iosText(13f, 600, tracking = 0.02f, color = IosTokens.TEXT_SECONDARY)
        })
        storFree = TextView(context).apply { iosText(30f, 700, tracking = -0.01f) }
        box.addView(storFree, LinearLayout.LayoutParams(-2, -2).apply { topMargin = (6 * unit).toInt() })
        storUsed = TextView(context).apply { iosText(13f, 500, color = IosTokens.TEXT_SECONDARY) }
        box.addView(storUsed, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = (12 * unit).toInt() })
        storBar = BarView(context, 8f * unit)
        box.addView(storBar, LinearLayout.LayoutParams(-1, -2))
        g.addView(box, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        updateStorage()
        return g
    }

    private fun notesWidget(): View {
        val g = card()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * unit).toInt(), (16 * unit).toInt(), (20 * unit).toInt(), (14 * unit).toInt())
        }
        box.addView(TextView(context).apply {
            text = "Notes"
            iosText(13f, 600, tracking = 0.02f, color = 0xFFFFD60A.toInt())
        })
        val et = EditText(context).apply {
            background = null
            hint = "Tap to write a note"
            setHintTextColor(IosTokens.TEXT_SECONDARY)
            iosText(17f, 400)
            gravity = Gravity.TOP
            setPadding(0, (8 * unit).toInt(), 0, 0)
            setText(Prefs.getString(context, Keys.NOTE, ""))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    Prefs.putString(context, Keys.NOTE, s?.toString().orEmpty(), bump = false)
                }
            })
        }
        box.addView(et, LinearLayout.LayoutParams(-1, 0, 1f))
        g.addView(box, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return g
    }

    // ------------------------------------------------------------ live data

    private fun updateClock() {
        val t = timeTv ?: return
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        val now = Date()
        t.text = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
        dateTv?.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
    }

    private fun updateBattery(i: Intent?, animate: Boolean) {
        i ?: return
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val frac = level / scale.toFloat()
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        batPct?.text = "${(frac * 100).toInt()}%"
        batState?.text = if (charging) "Charging" else "Battery"
        batRing?.color = when {
            charging -> IosTokens.SYSTEM_GREEN
            frac <= 0.2f -> 0xFFFF453A.toInt()
            else -> Color.WHITE
        }
        batRing?.setProgress(frac, animate)
    }

    private fun updateStorage() {
        try {
            val st = StatFs(Environment.getDataDirectory().path)
            val total = st.totalBytes.toDouble()
            val free = st.availableBytes.toDouble()
            val gb = 1024.0 * 1024.0 * 1024.0
            storFree?.text = String.format(Locale.getDefault(), "%.0f GB", free / gb)
            storUsed?.text = String.format(Locale.getDefault(), "%.0f of %.0f GB used", (total - free) / gb, total / gb)
            storBar?.setProgress(((total - free) / total).toFloat())
        } catch (e: Exception) {
            storFree?.text = "n/a"
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val timeFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, tickReceiver, timeFilter, ContextCompat.RECEIVER_EXPORTED)
        val sticky = ContextCompat.registerReceiver(
            context, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_EXPORTED
        )
        updateClock()
        updateBattery(sticky, false)
        updateStorage()
    }

    override fun onDetachedFromWindow() {
        try {
            context.unregisterReceiver(tickReceiver)
            context.unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            // already unregistered
        }
        super.onDetachedFromWindow()
    }
}
