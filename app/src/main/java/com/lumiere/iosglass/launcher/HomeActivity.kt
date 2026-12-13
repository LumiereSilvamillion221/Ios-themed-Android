package com.lumiere.iosglass.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.lumiere.iosglass.R
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.iosUnit
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.design.springTranslationY
import com.lumiere.iosglass.glass.Blur
import com.lumiere.iosglass.glass.GlassBackdrop
import com.lumiere.iosglass.glass.GlassView
import com.lumiere.iosglass.glass.Wallpaper
import java.util.concurrent.Executors
import kotlin.math.max

/** The iOS-styled home screen. Rebuilds itself whenever size, insets, wallpaper or installed apps change. */
class HomeActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var wallpaperView: ImageView
    private var content: FrameLayout? = null
    private var search: SearchOverlay? = null
    private var pager: ViewPager2? = null

    private var apps: List<AppInfo> = emptyList()
    private var icons: Map<String, Bitmap> = emptyMap()
    private var wallpaperSrc: Bitmap? = null
    private var wallStamp = -1L
    private var inset: Insets = Insets.NONE
    private var lastW = 0
    private var lastH = 0
    private var token = 0
    private var currentPage = 0

    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { reload() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaperView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, wi ->
            val i = wi.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            if (i != inset) {
                inset = i
                if (lastW > 0) reload()
            }
            wi
        }

        root.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            val w = r - l
            val h = b - t
            if (w > 0 && h > 0 && (w != lastW || h != lastH)) {
                lastW = w
                lastH = h
                reload()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (search != null) hideSearch() else pager?.setCurrentItem(0, true)
            }
        })
    }

    override fun onStart() {
        super.onStart()
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, f, ContextCompat.RECEIVER_EXPORTED)
        val stamp = Wallpaper.stamp(this)
        if (stamp != wallStamp) {
            wallStamp = stamp
            wallpaperSrc = null
            if (lastW > 0) reload()
        }
    }

    override fun onStop() {
        unregisterReceiver(packageReceiver)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        hideSearch()
        pager?.setCurrentItem(0, true)
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- data

    private fun reload() {
        if (lastW <= 0 || lastH <= 0) return
        val my = ++token
        val w = lastW
        val h = lastH
        val iconPx = (IosTokens.ICON_PT * iosUnit()).toInt().coerceAtLeast(24)
        val cachedWall = wallpaperSrc
        io.execute {
            try {
                val list = AppRepo.load(this)
                val map = HashMap<String, Bitmap>(list.size)
                for (a in list) {
                    try {
                        map[a.key] = IconRenderer.render(this, AppRepo.icon(this, a), iconPx)
                    } catch (e: Exception) {
                        // leave this icon blank rather than failing the whole home screen
                    }
                }
                val src = cachedWall ?: Wallpaper.load(this, w, h)
                val backdrop = Blur.makeBackdrop(src, w, h)
                ui.post {
                    if (my != token || isFinishing || isDestroyed) return@post
                    apps = list
                    icons = map
                    wallpaperSrc = src
                    wallpaperView.setImageBitmap(src)
                    GlassBackdrop.set(backdrop)
                    buildContent()
                }
            } catch (e: Exception) {
                // Executor shut down or low-memory: keep whatever is on screen.
            }
        }
    }

    // ---------------------------------------------------------------- layout

    private fun buildContent() {
        content?.let { root.removeView(it) }
        search = null
        val c = FrameLayout(this)
        content = c
        root.addView(c, FrameLayout.LayoutParams(-1, -1))

        val u = iosUnit()
        val dm = resources.displayMetrics
        val w = lastW
        val h = lastH
        val iconPx = (IosTokens.ICON_PT * u).toInt()
        val cols = if (w / dm.density >= 600f) 6 else 4
        val gap = (w - cols * iconPx) / (cols + 1f)
        val rowPitch = 96f * u

        val dockH = iconPx + 2f * IosTokens.DOCK_PAD_PT * u
        val bottomMargin = max(inset.bottom.toFloat(), 10f * u)
        val dockTop = h - bottomMargin - dockH
        val searchH = 46f * u
        val searchTop = dockTop - 14f * u - searchH
        val dotsH = 8f * u
        val dotsTop = searchTop - 14f * u - dotsH
        val gridTop = inset.top + 24f * u
        val rows = ((dotsTop - 8f * u - gridTop) / rowPitch).toInt().coerceIn(1, 6)
        val perPage = cols * rows

        val dockApps = DockPicker.pick(this, apps, 4)
        val gridApps = apps.filter { it !in dockApps }
        val pages: List<List<AppInfo>> = if (gridApps.isEmpty()) listOf(emptyList()) else gridApps.chunked(perPage)

        // ---- pager
        val vp = ViewPager2(this).apply {
            offscreenPageLimit = 1
            adapter = IconPageAdapter(pages, icons, cols, iconPx, gap, rowPitch, u, ::launchApp)
            (getChildAt(0) as? RecyclerView)?.overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = false
        }
        pager = vp
        c.addView(vp, FrameLayout.LayoutParams(w, (rows * rowPitch).toInt()).apply {
            gravity = Gravity.TOP or Gravity.START
            topMargin = gridTop.toInt()
        })
        vp.setCurrentItem(currentPage.coerceAtMost(pages.size - 1), false)

        // ---- dots
        val dots = PageDots(this, 3.5f * u, 9f * u).apply { count = pages.size; position = vp.currentItem.toFloat() }
        c.addView(dots, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = dotsTop.toInt()
        })
        vp.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                dots.position = position + positionOffset
            }
            override fun onPageSelected(position: Int) { currentPage = position }
        })

        // ---- search pill
        val pill = GlassView(this).apply { cornerRadiusPx = searchH / 2f }
        val pillRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        pillRow.addView(ImageView(this).apply { setImageResource(R.drawable.ic_search); alpha = 0.75f },
            LinearLayout.LayoutParams((16 * u).toInt(), (16 * u).toInt()))
        pillRow.addView(TextView(this).apply {
            text = "Search"
            iosText(15f, 500, color = 0xCCFFFFFF.toInt())
            setPadding((8 * u).toInt(), 0, 0, 0)
        })
        pill.addView(pillRow, FrameLayout.LayoutParams(-1, -1))
        pill.setOnClickListener { showSearch() }
        pill.installPressSpring(0.95f)
        c.addView(pill, FrameLayout.LayoutParams((140 * u).toInt(), searchH.toInt()).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = searchTop.toInt()
        })

        // ---- dock
        val x0 = gap + ((cols - 4) / 2) * (iconPx + gap)
        val dockLeft = (x0 - 18f * u).coerceAtLeast(8f * u)
        val dockRight = x0 + 4 * iconPx + 3 * gap + 18f * u
        val dock = GlassView(this).apply { cornerRadiusPx = IosTokens.DOCK_RADIUS_PT * u }
        dockApps.forEachIndexed { i, app ->
            val v = AppIconView(this, app, icons[app.key], iconPx, false, u)
            v.setOnClickListener { launchApp(app, it) }
            dock.addView(v, FrameLayout.LayoutParams(iconPx, iconPx).apply {
                leftMargin = (x0 + i * (iconPx + gap) - dockLeft).toInt()
                topMargin = (IosTokens.DOCK_PAD_PT * u).toInt()
            })
        }
        c.addView(dock, FrameLayout.LayoutParams((dockRight - dockLeft).toInt(), dockH.toInt()).apply {
            gravity = Gravity.TOP or Gravity.START
            leftMargin = dockLeft.toInt()
            topMargin = dockTop.toInt()
        })

        // Entrance: dock and search rise into place on a spring.
        dock.translationY = 36f * u
        pill.translationY = 36f * u
        dock.springTranslationY(0f)
        pill.springTranslationY(0f)
    }

    private fun launchApp(app: AppInfo, source: View) {
        hideSearch()
        AppRepo.launch(this, app, source)
    }

    // ---------------------------------------------------------------- search

    private fun showSearch() {
        if (search != null) return
        val o = SearchOverlay(this, apps, icons, inset.top, iosUnit(), ::launchApp) { hideSearch() }
        search = o
        root.addView(o, FrameLayout.LayoutParams(-1, -1))
        o.focusAndShowKeyboard()
    }

    private fun hideSearch() {
        val o = search ?: return
        search = null
        o.hideKeyboard()
        root.removeView(o)
    }
}
