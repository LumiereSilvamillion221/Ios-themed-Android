package com.lumiere.iosglass.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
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
import com.lumiere.iosglass.design.Cfg
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.Keys
import com.lumiere.iosglass.design.Motion
import com.lumiere.iosglass.design.Prefs
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.iosUnit
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.design.springScale
import com.lumiere.iosglass.glass.Blur
import com.lumiere.iosglass.glass.GlassBackdrop
import com.lumiere.iosglass.glass.GlassStyle
import com.lumiere.iosglass.glass.GlassView
import com.lumiere.iosglass.glass.Wallpaper
import com.lumiere.iosglass.today.TodayPage
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max

/** The iOS-styled home screen: Today View, icon pages, glass dock, search, edit mode, context menus. */
class HomeActivity : AppCompatActivity(), GridHost {

    private lateinit var root: FrameLayout
    private lateinit var wallpaperView: ImageView
    private lateinit var scrim: View
    private var content: FrameLayout? = null
    private var search: SearchOverlay? = null
    private var menu: ContextMenuOverlay? = null
    private var pager: ViewPager2? = null
    private var dock: GlassView? = null
    private var pill: GlassView? = null
    private var doneBtn: GlassView? = null

    private lateinit var cfg: Cfg
    private var prefStamp = 0L
    private var apps: List<AppInfo> = emptyList()
    private var dockApps: List<AppInfo> = emptyList()
    private var gridKeys: List<String> = emptyList()
    private var icons: Map<String, Bitmap> = emptyMap()
    private var wallpaperSrc: Bitmap? = null
    private var wallStamp = -1L
    private var inset: Insets = Insets.NONE
    private var lastW = 0
    private var lastH = 0
    private var token = 0
    private var currentPage = -1
    private var editing = false
    private var launching = false
    private var entrance = true

    // layout metrics (pixels) shared with the drag logic
    private var mIconPx = 0
    private var mCols = 4
    private var mRows = 1
    private var mGap = 0f
    private var mRowPitch = 0f
    private var mGridTop = 0f
    private var mPerPage = 4
    private var mOffset = 0
    private var mDockH = 0f
    private var mPageCount = 1

    // drag state
    private var dragApp: AppInfo? = null
    private var dragSource: AppIconView? = null
    private var dragGhost: ImageView? = null
    private var dragHighlight: View? = null
    private var dragCell = -1
    private var dragOffX = 0f
    private var dragOffY = 0f
    private var dragDownX = 0f
    private var dragDownY = 0f
    private var dragActive = false
    private var edgeDir = 0
    private val edgeRunnable = Runnable { pageByEdge() }

    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { reload() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyConfig()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaperView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))
        scrim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        root.addView(scrim, FrameLayout.LayoutParams(-1, -1))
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
                when {
                    menu != null -> menu?.dismiss()
                    search != null -> hideSearch()
                    editing -> exitEdit()
                    else -> pager?.setCurrentItem(mOffset, true)
                }
            }
        })
    }

    private fun applyConfig() {
        cfg = Cfg.load(this)
        GlassStyle.update(cfg)
        Motion.configure(cfg)
        prefStamp = Prefs.stamp(this)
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

        var needReload = false
        val stamp = Wallpaper.stamp(this)
        if (stamp != wallStamp) {
            wallStamp = stamp
            wallpaperSrc = null
            needReload = true
        }
        if (Prefs.stamp(this) != prefStamp) {
            applyConfig()
            currentPage = -1
            entrance = true
            needReload = true
        }
        if (needReload && lastW > 0) reload()
    }

    override fun onResume() {
        super.onResume()
        if (launching) {
            launching = false
            content?.let {
                it.alpha = 0f
                it.scaleX = 1.12f
                it.scaleY = 1.12f
                it.animate().alpha(1f).setDuration(Motion.ms(260)).start()
                it.springScale(1f)
            }
        }
    }

    override fun onStop() {
        unregisterReceiver(packageReceiver)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        menu?.dismiss()
        hideSearch()
        if (editing) exitEdit()
        pager?.setCurrentItem(mOffset, true)
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        io.shutdownNow()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- data

    private fun reload() {
        if (lastW <= 0 || lastH <= 0) return
        val my = ++token
        val w = lastW
        val h = lastH
        val c = cfg
        val iconPx = (IosTokens.ICON_PT * iosUnit() * c.iconSize / 100f).toInt().coerceAtLeast(24)
        val ratio = (IosTokens.ICON_CORNER_RATIO * c.corner / 100f).coerceIn(0.08f, 0.5f)
        val cachedWall = wallpaperSrc
        val scaleDown = GlassStyle.blurScaleDown
        val sat = GlassStyle.saturation
        io.execute {
            try {
                val list = AppRepo.applyOrder(this, AppRepo.load(this))
                val map = HashMap<String, Bitmap>(list.size)
                for (a in list) {
                    try {
                        map[a.key] = IconRenderer.render(this, AppRepo.icon(this, a), iconPx, ratio)
                    } catch (e: Exception) {
                        // leave this icon blank rather than failing the whole home screen
                    }
                }
                val src = cachedWall ?: Wallpaper.load(this, w, h)
                val backdrop = Blur.makeBackdrop(src, w, h, scaleDown = scaleDown, saturation = sat)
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
                // executor shut down or low memory: keep whatever is on screen
            }
        }
    }

    // ---------------------------------------------------------------- layout

    private fun rootLoc(): IntArray = IntArray(2).also { root.getLocationOnScreen(it) }

    private fun buildContent() {
        content?.let { root.removeView(it) }
        search?.let { root.removeView(it) }
        search = null
        menu?.let { root.removeView(it) }
        menu = null

        val c = FrameLayout(this)
        content = c
        root.addView(c, FrameLayout.LayoutParams(-1, -1))

        val u = iosUnit()
        val dm = resources.displayMetrics
        val w = lastW
        val h = lastH
        val iconPx = (IosTokens.ICON_PT * u * cfg.iconSize / 100f).toInt()
        val cols = if (w / dm.density >= 600f) cfg.cols + 2 else cfg.cols
        val gap = (w - cols * iconPx) / (cols + 1f)
        val rowPitch = (iconPx + 36f * u)

        val dockH = iconPx + 2f * IosTokens.DOCK_PAD_PT * u
        val bottomMargin = max(inset.bottom.toFloat(), 10f * u)
        val dockTop = h - bottomMargin - dockH
        val searchH = 46f * u
        val searchTop = dockTop - 14f * u - searchH
        val dotsH = 8f * u
        val dotsTop = searchTop - 14f * u - dotsH
        val gridTop = inset.top + 24f * u
        val rows = ((dotsTop - 8f * u - gridTop) / rowPitch).toInt().coerceIn(1, 7)
        val perPage = cols * rows

        mIconPx = iconPx; mCols = cols; mRows = rows; mGap = gap; mRowPitch = rowPitch
        mGridTop = gridTop; mPerPage = perPage; mDockH = dockH

        dockApps = DockPicker.pick(this, apps, 4)
        val gridApps = apps.filter { it !in dockApps }
        gridKeys = gridApps.map { it.key }
        val pages: List<List<AppInfo>> = if (gridApps.isEmpty()) listOf(emptyList()) else gridApps.chunked(perPage)
        mOffset = if (cfg.today) 1 else 0
        mPageCount = pages.size + mOffset

        // wallpaper: slightly oversized so parallax never shows an edge
        val par = cfg.parallax
        wallpaperView.scaleX = if (par) 1.12f else 1f
        wallpaperView.scaleY = if (par) 1.12f else 1f
        wallpaperView.translationX = 0f

        // ---- pager (full screen: Today page + icon pages)
        val vp = ViewPager2(this).apply {
            offscreenPageLimit = 1
            adapter = IconPageAdapter(
                cfg.today, pages, icons, cols, iconPx, gap, rowPitch, gridTop, u, cfg.labels, this@HomeActivity
            ) { ctx -> TodayPage(ctx, cfg, u, w, inset.top, inset.bottom) { showSearch() } }
            (getChildAt(0) as? RecyclerView)?.overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = false
            setPageTransformer(PageEffects.transformer(cfg.pageFx, cols))
        }
        pager = vp
        c.addView(vp, FrameLayout.LayoutParams(-1, -1))
        val start = if (currentPage < 0) mOffset else currentPage.coerceIn(0, mPageCount - 1)
        currentPage = start
        vp.setCurrentItem(start, false)

        // ---- dots
        val dots = PageDots(this, 3.5f * u, 9f * u).apply { count = mPageCount; position = start.toFloat() }
        c.addView(dots, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = dotsTop.toInt()
        })

        // ---- search pill
        val p = GlassView(this).apply { capsule = true }
        val pillRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        pillRow.addView(ImageView(this).apply { setImageResource(R.drawable.ic_search); alpha = 0.75f },
            LinearLayout.LayoutParams((16 * u).toInt(), (16 * u).toInt()))
        pillRow.addView(TextView(this).apply {
            text = "Search"
            iosText(15f, 500, color = 0xCCFFFFFF.toInt())
            setPadding((8 * u).toInt(), 0, 0, 0)
        })
        p.addView(pillRow, FrameLayout.LayoutParams(-1, -1))
        p.setOnClickListener { showSearch() }
        p.installPressSpring(0.95f)
        pill = p
        c.addView(p, FrameLayout.LayoutParams((140 * u).toInt(), searchH.toInt()).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = searchTop.toInt()
        })

        // ---- dock (icons centred in four slots)
        val n = dockApps.size
        val inner = 4 * iconPx + 3 * gap
        val dockLeft = ((w - inner) / 2f - 18f * u).coerceAtLeast(8f * u)
        val dockWidth = w - 2 * dockLeft
        val d = GlassView(this).apply { cornerPt = IosTokens.DOCK_RADIUS_PT }
        val used = n * iconPx + (n - 1).coerceAtLeast(0) * gap
        val firstX = (dockWidth - used) / 2f
        dockApps.forEachIndexed { i, app ->
            val v = AppIconView(this, app, icons[app.key], iconPx, false, u)
            v.setOnClickListener { if (!editing) onAppClick(app, it) }
            v.setOnLongClickListener { if (editing) false else { onAppLongPress(app, it); true } }
            d.addView(v, FrameLayout.LayoutParams(iconPx, iconPx).apply {
                leftMargin = (firstX + i * (iconPx + gap)).toInt()
                topMargin = (IosTokens.DOCK_PAD_PT * u).toInt()
            })
        }
        dock = d
        c.addView(d, FrameLayout.LayoutParams(dockWidth.toInt(), dockH.toInt()).apply {
            gravity = Gravity.TOP or Gravity.START
            leftMargin = dockLeft.toInt()
            topMargin = dockTop.toInt()
        })

        // ---- "Done" button for edit mode
        val done = GlassView(this).apply { capsule = true }
        done.addView(TextView(this).apply {
            text = "Done"
            iosText(16f, 600)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -1))
        done.setOnClickListener { exitEdit() }
        done.installPressSpring(0.92f)
        done.visibility = if (editing) View.VISIBLE else View.GONE
        doneBtn = done
        c.addView(done, FrameLayout.LayoutParams((76 * u).toInt(), (36 * u).toInt()).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = inset.top + (8 * u).toInt()
            rightMargin = (16 * u).toInt()
        })

        // ---- scroll-driven effects: dots, Today fade-out of dock/search, scrim, wallpaper parallax
        fun applyScroll(pos: Float) {
            dots.position = pos
            val todayF = if (mOffset == 1) (1f - pos).coerceIn(0f, 1f) else 0f
            d.alpha = 1f - todayF
            p.alpha = 1f - todayF
            d.translationY = todayF * dockH * 0.9f
            p.translationY = todayF * dockH * 0.9f
            scrim.alpha = todayF * 0.42f
            if (cfg.parallax && mPageCount > 1) {
                wallpaperView.translationX = (0.5f - pos / (mPageCount - 1)) * (w * 0.10f)
            }
        }
        applyScroll(start.toFloat())
        vp.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                applyScroll(position + positionOffset)
            }
            override fun onPageSelected(position: Int) { currentPage = position }
        })

        if (entrance) {
            entrance = false
            d.scaleX = 0.86f; d.scaleY = 0.86f; p.scaleX = 0.86f; p.scaleY = 0.86f
            d.springScale(1f)
            p.springScale(1f)
            vp.postDelayed({ forEachGridPage { it.playEntrance() } }, 60)
        }
    }

    private fun forEachGridPage(block: (IconGridPage) -> Unit) {
        val rv = pager?.getChildAt(0) as? RecyclerView ?: return
        for (i in 0 until rv.childCount) (rv.getChildAt(i) as? IconGridPage)?.let(block)
    }

    // ---------------------------------------------------------------- GridHost

    override fun isEditing(): Boolean = editing

    override fun onAppClick(app: AppInfo, view: View) {
        if (editing) return
        launchApp(app, view)
    }

    private fun launchApp(app: AppInfo, source: View) {
        menu?.dismiss()
        hideSearch()
        val c = content
        if (cfg.launchAnim && c != null) {
            val loc = IntArray(2)
            source.getLocationOnScreen(loc)
            val rl = rootLoc()
            c.pivotX = loc[0] - rl[0] + source.width / 2f
            c.pivotY = loc[1] - rl[1] + source.height / 2f
            launching = true
            c.animate().scaleX(1.14f).scaleY(1.14f).alpha(0f).setDuration(Motion.ms(240)).start()
        }
        val ok = AppRepo.launch(this, app, if (cfg.launchAnim) source else null)
        if (!ok) {
            launching = false
            c?.animate()?.scaleX(1f)?.scaleY(1f)?.alpha(1f)?.setDuration(Motion.ms(200))?.start()
        }
    }

    override fun onAppLongPress(app: AppInfo, view: View) {
        if (editing || menu != null) return
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val rl = rootLoc()
        val cx = loc[0] - rl[0] + view.width / 2f
        val top = (loc[1] - rl[1]).toFloat()
        val anchor = RectF(cx - mIconPx / 2f, top, cx + mIconPx / 2f, top + mIconPx)
        val inDock = dockApps.any { it.key == app.key }

        val items = ArrayList<ContextMenuOverlay.Item>()
        if (!inDock) items.add(ContextMenuOverlay.Item("Edit Home Screen") { enterEdit() })
        if (inDock) {
            if (dockApps.size > 1) items.add(ContextMenuOverlay.Item("Remove from Dock") { setDock(dockApps.filter { it.key != app.key }.map { it.key }) })
        } else {
            items.add(ContextMenuOverlay.Item("Add to Dock") {
                val keys = dockApps.map { it.key }.toMutableList()
                if (keys.size >= 4) keys.removeAt(keys.size - 1)
                keys.add(app.key)
                setDock(keys)
            })
        }
        items.add(ContextMenuOverlay.Item("App Info") {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")))
            } catch (e: Exception) { /* ignore */ }
        })
        if (!AppRepo.isSystemApp(this, app.pkg)) {
            items.add(ContextMenuOverlay.Item("Uninstall", destructive = true) {
                try {
                    startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")))
                } catch (e: Exception) { /* ignore */ }
            })
        }

        val m = ContextMenuOverlay(this, lastW, lastH, iosUnit(), anchor, icons[app.key], items) {
            menu?.let { root.removeView(it) }
            menu = null
        }
        menu = m
        root.addView(m, FrameLayout.LayoutParams(-1, -1))
    }

    private fun setDock(keys: List<String>) {
        Prefs.putString(this, Keys.DOCK, keys.joinToString("|"))
        prefStamp = Prefs.stamp(this)
        buildContent()
    }

    // ---------------------------------------------------------------- edit mode + drag

    private fun enterEdit() {
        editing = true
        forEachGridPage { it.setEditMode(true) }
        doneBtn?.let {
            it.visibility = View.VISIBLE
            it.scaleX = 0.6f; it.scaleY = 0.6f; it.alpha = 0f
            it.animate().alpha(1f).setDuration(Motion.ms(180)).start()
            it.springScale(1f)
        }
    }

    private fun exitEdit() {
        editing = false
        cancelDragVisuals()
        forEachGridPage { it.setEditMode(false) }
        doneBtn?.animate()?.alpha(0f)?.setDuration(Motion.ms(140))?.withEndAction { doneBtn?.visibility = View.GONE }?.start()
    }

    override fun dragForwarder(app: AppInfo, view: AppIconView): (MotionEvent) -> Boolean {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        return { e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragDownX = e.rawX
                    dragDownY = e.rawY
                    dragActive = false
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragActive && (abs(e.rawX - dragDownX) > slop || abs(e.rawY - dragDownY) > slop)) {
                        dragActive = true
                        startDrag(app, view, e)
                    }
                    if (dragActive) moveDrag(e)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragActive) endDrag(e.actionMasked == MotionEvent.ACTION_CANCEL)
                    dragActive = false
                    true
                }
                else -> true
            }
        }
    }

    private fun cellRect(idx: Int): RectF {
        val col = idx % mCols
        val row = idx / mCols
        val left = mGap + col * (mIconPx + mGap)
        val top = mGridTop + row * mRowPitch
        return RectF(left, top, left + mIconPx, top + mIconPx)
    }

    private fun cellAt(x: Float, y: Float): Int {
        val col = ((x - mGap / 2f) / (mIconPx + mGap)).toInt().coerceIn(0, mCols - 1)
        val row = ((y - mGridTop) / mRowPitch).toInt().coerceIn(0, mRows - 1)
        return row * mCols + col
    }

    private fun startDrag(app: AppInfo, view: AppIconView, e: MotionEvent) {
        val rl = rootLoc()
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val iconLeft = loc[0] - rl[0] + (view.width - mIconPx) / 2f
        val iconTop = (loc[1] - rl[1]).toFloat()

        val hl = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = mIconPx * IosTokens.ICON_CORNER_RATIO
                setColor(Color.argb(60, 255, 255, 255))
            }
            alpha = 0f
        }
        root.addView(hl, FrameLayout.LayoutParams(mIconPx, mIconPx))
        dragHighlight = hl

        val g = ImageView(this).apply {
            icons[app.key]?.let { setImageBitmap(it) }
            elevation = 24f
        }
        root.addView(g, FrameLayout.LayoutParams(mIconPx, mIconPx))
        g.x = iconLeft
        g.y = iconTop
        g.springScale(1.14f)

        dragOffX = (iconLeft + mIconPx / 2f) - (e.rawX - rl[0])
        dragOffY = (iconTop + mIconPx / 2f) - (e.rawY - rl[1])
        dragGhost = g
        dragApp = app
        dragSource = view
        dragCell = -1
        view.alpha = 0.18f
    }

    private fun moveDrag(e: MotionEvent) {
        val g = dragGhost ?: return
        val rl = rootLoc()
        val fx = e.rawX - rl[0]
        val fy = e.rawY - rl[1]
        g.x = fx + dragOffX - mIconPx / 2f
        g.y = fy + dragOffY - mIconPx / 2f

        val cell = cellAt(fx, fy)
        if (cell != dragCell) {
            dragCell = cell
            val r = cellRect(cell)
            dragHighlight?.apply {
                if (alpha == 0f) { x = r.left; y = r.top; animate().alpha(1f).setDuration(Motion.ms(120)).start() }
                else animate().x(r.left).y(r.top).setDuration(Motion.ms(160)).start()
            }
        }

        val edge = 40 * iosUnit()
        val dir = when {
            fx < edge -> -1
            fx > lastW - edge -> 1
            else -> 0
        }
        if (dir != edgeDir) {
            edgeDir = dir
            ui.removeCallbacks(edgeRunnable)
            if (dir != 0) ui.postDelayed(edgeRunnable, Motion.ms(650))
        }
    }

    private fun pageByEdge() {
        val vp = pager ?: return
        val next = vp.currentItem + edgeDir
        if (edgeDir != 0 && next >= mOffset && next < mPageCount) {
            vp.setCurrentItem(next, true)
            dragCell = -1
            ui.postDelayed(edgeRunnable, Motion.ms(800))
        }
    }

    private fun endDrag(cancelled: Boolean) {
        ui.removeCallbacks(edgeRunnable)
        edgeDir = 0
        val app = dragApp
        val gp = (pager?.currentItem ?: 0) - mOffset
        val cell = dragCell
        val ghost = dragGhost
        val hl = dragHighlight
        val src = dragSource

        dragApp = null; dragGhost = null; dragHighlight = null; dragSource = null

        if (app == null || cancelled || gp < 0 || cell < 0) {
            src?.alpha = 1f
            ghost?.let { g -> g.animate().alpha(0f).setDuration(Motion.ms(150)).withEndAction { root.removeView(g) }.start() }
            hl?.let { root.removeView(it) }
            return
        }

        val r = cellRect(cell)
        hl?.let { root.removeView(it) }
        ghost?.animate()?.x(r.left)?.y(r.top)?.scaleX(1f)?.scaleY(1f)?.setDuration(Motion.ms(180))?.withEndAction {
            ghost?.let { root.removeView(it) }
            val list = gridKeys.toMutableList()
            list.remove(app.key)
            val idx = (gp * mPerPage + cell).coerceIn(0, list.size)
            list.add(idx, app.key)
            Prefs.putString(this, Keys.ORDER, list.joinToString("|"))
            prefStamp = Prefs.stamp(this)
            apps = AppRepo.applyOrder(this, apps)
            buildContent()
        }?.start()
    }

    private fun cancelDragVisuals() {
        ui.removeCallbacks(edgeRunnable)
        dragGhost?.let { root.removeView(it) }
        dragHighlight?.let { root.removeView(it) }
        dragSource?.alpha = 1f
        dragGhost = null; dragHighlight = null; dragSource = null; dragApp = null
    }

    // ---------------------------------------------------------------- search

    private fun showSearch() {
        if (search != null) return
        val o = SearchOverlay(this, apps, icons, inset.top, iosUnit(), { a, v -> launchApp(a, v) }) { hideSearch() }
        search = o
        root.addView(o, FrameLayout.LayoutParams(-1, -1))
        o.focusAndShowKeyboard()
    }

    private fun hideSearch() {
        val o = search ?: return
        search = null
        o.dismiss { root.removeView(o) }
    }
}
