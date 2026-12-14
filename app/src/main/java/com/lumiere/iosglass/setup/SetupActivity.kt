package com.lumiere.iosglass.setup

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lumiere.iosglass.R
import com.lumiere.iosglass.design.Cfg
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.Keys
import com.lumiere.iosglass.design.Motion
import com.lumiere.iosglass.design.Prefs
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.iosUnit
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.glass.Blur
import com.lumiere.iosglass.glass.GlassBackdrop
import com.lumiere.iosglass.glass.GlassStyle
import com.lumiere.iosglass.glass.GlassView
import com.lumiere.iosglass.glass.Wallpaper
import com.lumiere.iosglass.launcher.PageEffects
import java.util.concurrent.Executors

/** Settings: every card is real Liquid Glass, so appearance sliders preview live right here. */
class SetupActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var wallpaperView: ImageView
    private lateinit var column: LinearLayout
    private var inset: Insets = Insets.NONE
    private var lastW = 0
    private var lastH = 0

    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private val u get() = iosUnit()
    private val backdropRunnable = Runnable { refreshBackdrop() }

    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            io.execute {
                val ok = Wallpaper.saveFrom(this, uri)
                ui.post { if (ok) refreshBackdrop() }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyStyle()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaperView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))

        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        scroll.addView(column, FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, wi ->
            inset = wi.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            applyPadding()
            wi
        }
        root.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            val w = r - l
            val h = b - t
            if (w > 0 && h > 0 && (w != lastW || h != lastH)) {
                lastW = w
                lastH = h
                refreshBackdrop()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        io.shutdownNow()
        super.onDestroy()
    }

    private fun applyStyle() {
        val cfg = Cfg.load(this)
        GlassStyle.update(cfg)
        Motion.configure(cfg)
    }

    private fun applyPadding() {
        val side = (16 * u).toInt()
        column.setPadding(side, inset.top + (24 * u).toInt(), side, inset.bottom + (32 * u).toInt())
    }

    private fun refreshBackdrop() {
        val w = lastW
        val h = lastH
        if (w <= 0 || h <= 0) return
        val scaleDown = GlassStyle.blurScaleDown
        val sat = GlassStyle.saturation
        io.execute {
            try {
                val src = Wallpaper.load(this, w, h)
                val backdrop = Blur.makeBackdrop(src, w, h, scaleDown = scaleDown, saturation = sat)
                ui.post {
                    if (isFinishing || isDestroyed) return@post
                    wallpaperView.setImageBitmap(src)
                    GlassBackdrop.set(backdrop)
                }
            } catch (e: Exception) {
                // keep current visuals
            }
        }
    }

    /** A setting changed: update the live material and re-blur shortly after the user stops dragging. */
    private fun onSettingChanged() {
        applyStyle()
        GlassBackdrop.invalidateAll()
        ui.removeCallbacks(backdropRunnable)
        ui.postDelayed(backdropRunnable, 140)
    }

    // ---------------------------------------------------------------- content

    private fun render() {
        applyPadding()
        column.removeAllViews()
        val cfg = Cfg.load(this)

        column.addView(TextView(this).apply {
            text = "iOS Glass"
            iosText(34f, 700, tracking = 0.011f)
            setPadding((6 * u).toInt(), 0, 0, 0)
        })
        column.addView(TextView(this).apply {
            text = "Liquid Glass launcher for Android"
            iosText(15f, 400, color = IosTokens.TEXT_SECONDARY)
            setPadding((6 * u).toInt(), (4 * u).toInt(), 0, (22 * u).toInt())
        })

        section("SET UP")
        column.addView(card(
            nav("Default home app", if (isDefaultHome()) "iOS Glass" else "Not set") { openHomeSettings() },
            nav("Wallpaper", "Choose Photo") { picker.launch("image/*") },
            nav("Reset Wallpaper", null) { Wallpaper.clearCustom(this); refreshBackdrop() }
        ))

        section("GLASS")
        column.addView(card(
            slider("Blur", Keys.GLASS_BLUR, 0, 100, 60, cfg.glassBlur) { "$it%" },
            slider("Tint", Keys.GLASS_TINT, 0, 100, 35, cfg.glassTint) { "$it%" },
            slider("Softness", Keys.GLASS_SOFT, 0, 100, 70, cfg.glassSoft) { "$it%" },
            slider("Corner radius", Keys.CORNER, 50, 160, 100, cfg.corner) { "$it%" },
            segmented("Tone", Keys.TONE, listOf("Light", "Dark", "Clear"), cfg.tone)
        ))

        section("HOME SCREEN")
        column.addView(card(
            slider("Icon size", Keys.ICON_SIZE, 80, 120, 100, cfg.iconSize) { "$it%" },
            segmented("Columns", Keys.COLS, listOf("4", "5"), cfg.cols - 4, offset = 4),
            toggle("Icon labels", Keys.LABELS, cfg.labels),
            toggle("Today View (swipe right)", Keys.TODAY, cfg.today)
        ))

        section("TODAY WIDGETS")
        column.addView(card(
            toggle("Clock", Keys.W_CLOCK, cfg.wClock),
            toggle("Battery", Keys.W_BATTERY, cfg.wBattery),
            toggle("Storage", Keys.W_STORAGE, cfg.wStorage),
            toggle("Notes", Keys.W_NOTES, cfg.wNotes)
        ))

        section("ANIMATION")
        column.addView(card(
            slider("Speed", Keys.ANIM_SPEED, 50, 200, 100, cfg.animSpeed) { "${it}%" },
            segmented("Spring", Keys.SPRING, listOf("Smooth", "Balanced", "Bouncy"), cfg.spring),
            segmented("Page effect", Keys.PAGE_FX, PageEffects.names, cfg.pageFx),
            toggle("Wallpaper parallax", Keys.PARALLAX, cfg.parallax),
            toggle("App launch zoom", Keys.LAUNCH_ANIM, cfg.launchAnim)
        ))

        section("RESET")
        column.addView(card(
            nav("Reset appearance and animation", null) { Prefs.resetCustomization(this); onSettingChanged(); render() },
            nav("Reset icon order and dock", null) { Prefs.resetLayout(this) }
        ))

        section("DEVICE")
        column.addView(card(
            info("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            info("Model", Build.MODEL)
        ))

        section("ABOUT THIS BUILD")
        column.addView(card(TextView(this).apply {
            text = "Home screen, Today View with widgets, jiggle mode with drag-to-reorder, long-press " +
                "menus and the animation system are included. Control Center, Notification Center and " +
                "the lock screen come next and will use an Accessibility Service and Notification " +
                "access (no root, no Shizuku). Long-press an icon on the home screen for the menu."
            iosText(14f, 400, color = IosTokens.TEXT_SECONDARY)
            setLineSpacing(0f, 1.15f)
            setPadding((18 * u).toInt(), (16 * u).toInt(), (18 * u).toInt(), (16 * u).toInt())
        }))
    }

    private fun section(title: String) {
        column.addView(TextView(this).apply {
            text = title
            iosText(13f, 500, tracking = 0.02f, color = IosTokens.TEXT_SECONDARY)
            setPadding((18 * u).toInt(), (10 * u).toInt(), 0, (8 * u).toInt())
        })
    }

    private fun card(vararg rows: View): GlassView {
        val g = GlassView(this).apply {
            cornerPt = IosTokens.GLASS_CARD_RADIUS_PT
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (18 * u).toInt() }
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rows.forEachIndexed { i, v ->
            if (i > 0) {
                val line = View(this).apply { setBackgroundColor(Color.argb(40, 255, 255, 255)) }
                list.addView(line, LinearLayout.LayoutParams(-1, 1).apply { leftMargin = (18 * u).toInt() })
            }
            list.addView(v)
        }
        g.addView(list, FrameLayout.LayoutParams(-1, -2))
        return g
    }

    private fun baseRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = (52 * u).toInt()
        setPadding((18 * u).toInt(), 0, (16 * u).toInt(), 0)
    }

    private fun title(t: String) = TextView(this).apply { text = t; iosText(17f, 400) }

    private fun info(t: String, value: String): View {
        val r = baseRow()
        r.addView(title(t), LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(TextView(this).apply { text = value; iosText(17f, 400, color = IosTokens.TEXT_SECONDARY); maxLines = 1 })
        return r
    }

    private fun nav(t: String, value: String?, onClick: () -> Unit): View {
        val r = baseRow()
        r.addView(title(t), LinearLayout.LayoutParams(0, -2, 1f))
        if (value != null) r.addView(TextView(this).apply { text = value; iosText(17f, 400, color = IosTokens.TEXT_SECONDARY); maxLines = 1 })
        r.addView(ImageView(this).apply { setImageResource(R.drawable.ic_chevron) },
            LinearLayout.LayoutParams((18 * u).toInt(), (18 * u).toInt()).apply { leftMargin = (6 * u).toInt() })
        r.setOnClickListener { onClick() }
        r.installPressSpring(0.985f)
        return r
    }

    private fun toggle(t: String, key: String, current: Boolean): View {
        val r = baseRow()
        r.addView(title(t), LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(IosSwitch(this, current) { v -> Prefs.putBool(this, key, v); onSettingChanged() })
        return r
    }

    private fun slider(t: String, key: String, min: Int, max: Int, def: Int, current: Int, fmt: (Int) -> String): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (8 * u).toInt(), 0, (4 * u).toInt())
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((18 * u).toInt(), (6 * u).toInt(), (18 * u).toInt(), 0)
        }
        val valueTv = TextView(this).apply { text = fmt(current); iosText(17f, 400, color = IosTokens.TEXT_SECONDARY) }
        head.addView(title(t), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(valueTv)
        box.addView(head)
        box.addView(GlassSlider(this, min, max, current.coerceIn(min, max)) { v ->
            valueTv.text = fmt(v)
            Prefs.putInt(this, key, v)
            onSettingChanged()
        })
        return box
    }

    private fun segmented(t: String, key: String, options: List<String>, current: Int, offset: Int = 0): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * u).toInt(), (12 * u).toInt(), (18 * u).toInt(), (12 * u).toInt())
        }
        box.addView(title(t))
        box.addView(Segmented(this, options, current) { i ->
            Prefs.putInt(this, key, i + offset)
            onSettingChanged()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (8 * u).toInt() })
        return box
    }

    // ---------------------------------------------------------------- helpers

    private fun isDefaultHome(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val ri = packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == packageName
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
