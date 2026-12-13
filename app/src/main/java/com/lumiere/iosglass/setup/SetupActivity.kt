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
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.iosUnit
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.glass.Blur
import com.lumiere.iosglass.glass.GlassBackdrop
import com.lumiere.iosglass.glass.GlassView
import com.lumiere.iosglass.glass.Wallpaper
import java.util.concurrent.Executors

/** Settings and setup screen, styled like an iOS grouped list on Liquid Glass cards. */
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
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaperView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))

        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER; isFillViewport = false }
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
        io.shutdownNow()
        super.onDestroy()
    }

    private fun applyPadding() {
        val side = (16 * u).toInt()
        column.setPadding(side, inset.top + (24 * u).toInt(), side, inset.bottom + (32 * u).toInt())
    }

    private fun refreshBackdrop() {
        val w = lastW
        val h = lastH
        if (w <= 0 || h <= 0) return
        io.execute {
            try {
                val src = Wallpaper.load(this, w, h)
                val backdrop = Blur.makeBackdrop(src, w, h)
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

    // ---------------------------------------------------------------- content

    private fun render() {
        applyPadding()
        column.removeAllViews()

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
            row("Default home app", if (isDefaultHome()) "iOS Glass" else "Not set") { openHomeSettings() },
            row("Wallpaper", "Choose Photo") { picker.launch("image/*") },
            row("Reset Wallpaper", null) {
                Wallpaper.clearCustom(this)
                refreshBackdrop()
            }
        ))

        section("DEVICE")
        column.addView(card(
            row("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", null),
            row("Model", Build.MODEL, null),
            row("Glass engine", "Blurred backdrop + refraction rim", null)
        ))

        section("ABOUT THIS BUILD")
        val about = TextView(this).apply {
            text = "This build provides the home screen: iOS-style icon grid, Liquid Glass dock and " +
                "search, and app search. Control Center, Notification Center and the lock screen " +
                "come next. They will use an Accessibility Service and Notification access " +
                "(no root, no Shizuku). The stock status bar, shade and secure lock screen cannot be " +
                "replaced by an ordinary app; they can only be covered or intercepted."
            iosText(14f, 400, color = IosTokens.TEXT_SECONDARY)
            setLineSpacing(0f, 1.15f)
            setPadding((18 * u).toInt(), (16 * u).toInt(), (18 * u).toInt(), (16 * u).toInt())
        }
        column.addView(card(about))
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
            cornerRadiusPx = IosTokens.GLASS_CARD_RADIUS_PT * u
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

    private fun row(title: String, value: String?, onClick: (() -> Unit)?): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = (52 * u).toInt()
            setPadding((18 * u).toInt(), 0, (14 * u).toInt(), 0)
        }
        r.addView(TextView(this).apply { text = title; iosText(17f, 400) },
            LinearLayout.LayoutParams(0, -2, 1f))
        if (value != null) {
            r.addView(TextView(this).apply {
                text = value
                iosText(17f, 400, color = IosTokens.TEXT_SECONDARY)
                maxLines = 1
            })
        }
        if (onClick != null) {
            r.addView(ImageView(this).apply { setImageResource(R.drawable.ic_chevron) },
                LinearLayout.LayoutParams((18 * u).toInt(), (18 * u).toInt()).apply { leftMargin = (6 * u).toInt() })
            r.setOnClickListener { onClick() }
            r.installPressSpring(0.985f)
        }
        return r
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
