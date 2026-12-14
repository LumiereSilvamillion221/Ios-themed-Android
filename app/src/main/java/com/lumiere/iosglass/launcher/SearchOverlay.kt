package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.lumiere.iosglass.R
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.Motion
import com.lumiere.iosglass.design.springScale
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.design.springTranslationY
import com.lumiere.iosglass.glass.GlassView

/** Spotlight-style app search: dimmed screen, glass card, live filtering. */
class SearchOverlay(
    context: Context,
    private val apps: List<AppInfo>,
    private val icons: Map<String, Bitmap>,
    private val topInset: Int,
    private val unit: Float,
    private val onLaunch: (AppInfo, View) -> Unit,
    private val onClose: () -> Unit
) : FrameLayout(context) {

    private val input: EditText
    private val results: LinearLayout
    private val card: GlassView
    private val dim: View

    init {
        dim = View(context).apply {
            setBackgroundColor(Color.argb(120, 0, 0, 0))
            setOnClickListener { onClose() }
        }
        addView(dim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        card = GlassView(context).apply { cornerPt = IosTokens.GLASS_CARD_RADIUS_PT }
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((16 * unit).toInt(), 0, (16 * unit).toInt(), 0)
        }
        val glyph = ImageView(context).apply { setImageResource(R.drawable.ic_search); alpha = 0.7f }
        bar.addView(glyph, LinearLayout.LayoutParams((20 * unit).toInt(), (20 * unit).toInt()))
        input = EditText(context).apply {
            background = null
            hint = "Search"
            setHintTextColor(IosTokens.TEXT_SECONDARY)
            iosText(17f, 400)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding((10 * unit).toInt(), 0, 0, 0)
        }
        bar.addView(input, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        column.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (52 * unit).toInt()))

        results = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(context).apply { overScrollMode = OVER_SCROLL_NEVER }
        scroll.addView(results)
        column.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (330 * unit).toInt()))
        card.addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP
            topMargin = topInset + (12 * unit).toInt()
            leftMargin = (16 * unit).toInt()
            rightMargin = (16 * unit).toInt()
        })

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { refresh(s?.toString().orEmpty()) }
        })
        input.setOnEditorActionListener { _, _, _ ->
            matches(input.text.toString()).firstOrNull()?.let { onLaunch(it, input) }
            true
        }

        refresh("")
        card.translationY = -50f * unit
        card.scaleX = 0.94f
        card.scaleY = 0.94f
        card.alpha = 0f
        dim.alpha = 0f
        dim.animate().alpha(1f).setDuration(Motion.ms(220)).start()
        card.animate().alpha(1f).setDuration(Motion.ms(200)).start()
        card.springTranslationY(0f)
        card.springScale(1f)
    }

    private fun matches(q: String): List<AppInfo> =
        if (q.isBlank()) apps.take(6) else apps.filter { it.label.contains(q.trim(), ignoreCase = true) }.take(10)

    private fun refresh(q: String) {
        results.removeAllViews()
        for (app in matches(q)) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((16 * unit).toInt(), (7 * unit).toInt(), (16 * unit).toInt(), (7 * unit).toInt())
                setOnClickListener { onLaunch(app, this) }
                installPressSpring(0.97f)
            }
            val img = ImageView(context).apply { icons[app.key]?.let { setImageBitmap(it) } }
            row.addView(img, LinearLayout.LayoutParams((42 * unit).toInt(), (42 * unit).toInt()))
            val name = TextView(context).apply {
                text = app.label
                iosText(17f, 400)
                setPadding((14 * unit).toInt(), 0, 0, 0)
            }
            row.addView(name)
            results.addView(row)
        }
    }

    fun dismiss(onEnd: () -> Unit) {
        hideKeyboard()
        dim.animate().alpha(0f).setDuration(Motion.ms(180)).start()
        card.animate().alpha(0f).translationY(-30f * unit).scaleX(0.96f).scaleY(0.96f)
            .setDuration(Motion.ms(180)).withEndAction { onEnd() }.start()
    }

    fun focusAndShowKeyboard() {
        input.requestFocus()
        input.post {
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    fun hideKeyboard() {
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(input.windowToken, 0)
    }
}
