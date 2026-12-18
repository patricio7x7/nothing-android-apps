package com.nothing.quickswipe

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var overlayBadge: TextView
    private lateinit var a11yBadge: TextView
    private lateinit var batteryBadge: TextView
    private lateinit var toggleBtn: Button

    private lateinit var posFullTopBtn: Button
    private lateinit var posBothEdgesBtn: Button
    private lateinit var posTopBtn: Button
    private lateinit var posLeftBtn: Button
    private lateinit var posRightBtn: Button

    private lateinit var widthLabel: TextView
    private lateinit var widthSeek: SeekBar
    private lateinit var heightLabel: TextView
    private lateinit var heightSeek: SeekBar
    private lateinit var offsetLabel: TextView
    private lateinit var offsetSeek: SeekBar
    private lateinit var opacityLabel: TextView
    private lateinit var opacitySeek: SeekBar

    private val bgColor = Color.parseColor("#000000")
    private val cardColor = Color.parseColor("#141414")
    private val borderColor = Color.parseColor("#2A2A2A")
    private val redColor = Color.parseColor("#D71921")
    private val greenColor = Color.parseColor("#16A34A")
    private val textColor = Color.parseColor("#FFFFFF")
    private val mutedColor = Color.parseColor("#9E9E9E")
    private val btnBgColor = Color.parseColor("#222222")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        syncSlidersFromPrefs()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun cardDrawable(): GradientDrawable = GradientDrawable().apply {
        setColor(cardColor)
        cornerRadius = dp(16).toFloat()
        setStroke(dp(1).coerceAtLeast(1), borderColor)
    }

    private fun pillDrawable(color: Int, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(10).toFloat()
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1).coerceAtLeast(1), stroke)
            }
        }

    private fun badgeDrawable(active: Boolean): GradientDrawable = GradientDrawable().apply {
        setColor(if (active) Color.parseColor("#142E1D") else Color.parseColor("#2A1516"))
        cornerRadius = dp(999).toFloat()
        setStroke(dp(1).coerceAtLeast(1), if (active) greenColor else redColor)
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(32))
        }

        // Header
        root.addView(TextView(this).apply {
            text = "QUICKSWIPE"
            setTextColor(textColor)
            textSize = 22f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.08f
        })
        root.addView(TextView(this).apply {
            text = "v1.1 • Single-swipe Quick Settings • Zero network access"
            setTextColor(mutedColor)
            textSize = 12f
            setPadding(0, dp(4), 0, dp(18))
        })

        // Status + Toggle Card
        val mainCard = makeCard().apply {
            addView(sectionHeader("SERVICE CONTROL"))

            val statusRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(14))
            }
            overlayBadge = makeBadge("OVERLAY")
            a11yBadge = makeBadge("A11Y")
            batteryBadge = makeBadge("BATTERY")
            statusRow.addView(overlayBadge, marginRightLp(8))
            statusRow.addView(a11yBadge, marginRightLp(8))
            statusRow.addView(batteryBadge)
            addView(statusRow)

            toggleBtn = Button(this@MainActivity).apply {
                text = "START OVERLAY"
                setTextColor(textColor)
                textSize = 14f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                isAllCaps = false
                background = pillDrawable(redColor)
                setPadding(dp(12), dp(14), dp(12), dp(14))
                setOnClickListener { onToggleOverlay() }
            }
            addView(toggleBtn, fullWidthLp())

            addView(TextView(this@MainActivity).apply {
                text = "Swipe down once on any handle for full Quick Settings.\nSwipe left or right for Notifications."
                setTextColor(mutedColor)
                textSize = 12f
                setLineSpacing(dp(2).toFloat(), 1f)
                setPadding(0, dp(12), 0, 0)
            })
        }
        root.addView(mainCard, cardLp())

        // Setup Steps Card
        val setupCard = makeCard().apply {
            addView(sectionHeader("SETUP STEPS"))

            addView(makeSettingsButton("1. Display Over Other Apps") {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivitySafe(intent)
            }, fullWidthLp(bottomMargin = 8))

            addView(makeSettingsButton("2. Accessibility Service Toggle") {
                startActivitySafe(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }, fullWidthLp(bottomMargin = 8))

            addView(makeSettingsButton("3. Unrestricted Battery Optimization") {
                startActivitySafe(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }, fullWidthLp(bottomMargin = 0))
        }
        root.addView(setupCard, cardLp())

        // Handle Customization Card
        val handleCard = makeCard().apply {
            addView(sectionHeader("HANDLE POSITION & SIZE"))

            // Row 1: Wide-reach modes
            val wideRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(6))
            }
            posFullTopBtn = makePosButton("FULL TOP") { selectPosition(HandlePosition.FULL_TOP) }
            posBothEdgesBtn = makePosButton("BOTH 2/3") { selectPosition(HandlePosition.BOTH_EDGES) }
            val halfLp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            wideRow.addView(posFullTopBtn, LinearLayout.LayoutParams(halfLp).apply { rightMargin = dp(6) })
            wideRow.addView(posBothEdgesBtn, halfLp)
            addView(wideRow)

            // Row 2: Classic single-edge modes
            val posRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, dp(10))
            }
            posTopBtn = makePosButton("TOP") { selectPosition(HandlePosition.TOP) }
            posLeftBtn = makePosButton("LEFT") { selectPosition(HandlePosition.LEFT) }
            posRightBtn = makePosButton("RIGHT") { selectPosition(HandlePosition.RIGHT) }

            val segLp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            posRow.addView(posTopBtn, LinearLayout.LayoutParams(segLp).apply { rightMargin = dp(6) })
            posRow.addView(posLeftBtn, LinearLayout.LayoutParams(segLp).apply { rightMargin = dp(6) })
            posRow.addView(posRightBtn, segLp)
            addView(posRow)

            addView(TextView(this@MainActivity).apply {
                text = "Note: Android overlays block taps underneath them, so BOTH 2/3 hugs both side edges and FULL TOP spans the entire top edge without blocking scrolling or buttons."
                setTextColor(Color.parseColor("#8A8A8A"))
                textSize = 11f
                setPadding(0, 0, 0, dp(14))
            })

            // Width slider (10..300 dp)
            widthLabel = makeSliderLabel()
            widthSeek = makeSeekBar(290) { progress ->
                val value = progress + 10
                Prefs.setWidthDp(this@MainActivity, value)
                updateWidthLabel(value)
                OverlayHandleService.update(this@MainActivity)
            }
            addView(widthLabel)
            addView(widthSeek, fullWidthLp(bottomMargin = 12))

            // Height slider (12..800 dp)
            heightLabel = makeSliderLabel()
            heightSeek = makeSeekBar(788) { progress ->
                val value = progress + 12
                Prefs.setHeightDp(this@MainActivity, value)
                heightLabel.text = "Height: ${value}dp"
                OverlayHandleService.update(this@MainActivity)
            }
            addView(heightLabel)
            addView(heightSeek, fullWidthLp(bottomMargin = 12))

            // Offset slider (0..300 dp)
            offsetLabel = makeSliderLabel()
            offsetSeek = makeSeekBar(300) { progress ->
                Prefs.setOffsetDp(this@MainActivity, progress)
                offsetLabel.text = "Edge Offset: ${progress}dp"
                OverlayHandleService.update(this@MainActivity)
            }
            addView(offsetLabel)
            addView(offsetSeek, fullWidthLp(bottomMargin = 12))

            // Opacity slider (0..100%)
            opacityLabel = makeSliderLabel()
            opacitySeek = makeSeekBar(100) { progress ->
                Prefs.setOpacity(this@MainActivity, progress)
                opacityLabel.text = if (progress == 0) {
                    "Opacity: 0% (invisible)"
                } else {
                    "Opacity: $progress%"
                }
                OverlayHandleService.update(this@MainActivity)
            }
            addView(opacityLabel)
            addView(opacitySeek, fullWidthLp(bottomMargin = 4))
        }
        root.addView(handleCard, cardLp())

        // Privacy Footer
        root.addView(TextView(this).apply {
            text = "Privacy: Zero internet permission • Zero analytics • Accessibility service cannot read screen content."
            setTextColor(Color.parseColor("#6E6E6E"))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(4))
        })

        scroll.addView(root)
        return scroll
    }

    private fun makeCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardDrawable()
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    private fun cardLp(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) }

    private fun fullWidthLp(bottomMargin: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { this.bottomMargin = dp(bottomMargin) }

    private fun marginRightLp(dpVal: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = dp(dpVal) }

    private fun sectionHeader(label: String): TextView = TextView(this).apply {
        text = label
        setTextColor(mutedColor)
        textSize = 11f
        typeface = Typeface.MONOSPACE
        letterSpacing = 0.08f
        setPadding(0, 0, 0, dp(10))
    }

    private fun makeBadge(label: String): TextView = TextView(this).apply {
        text = label
        setTextColor(textColor)
        textSize = 10f
        typeface = Typeface.MONOSPACE
        setPadding(dp(10), dp(4), dp(10), dp(4))
        background = badgeDrawable(false)
    }

    private fun makeSettingsButton(title: String, onClick: () -> Unit): Button = Button(this).apply {
        text = title
        setTextColor(textColor)
        textSize = 13f
        isAllCaps = false
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        background = pillDrawable(btnBgColor, borderColor)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        setOnClickListener { onClick() }
    }

    private fun makePosButton(title: String, onClick: () -> Unit): Button = Button(this).apply {
        text = title
        setTextColor(textColor)
        textSize = 12f
        typeface = Typeface.MONOSPACE
        isAllCaps = false
        background = pillDrawable(btnBgColor, borderColor)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        setOnClickListener { onClick() }
    }

    private fun makeSliderLabel(): TextView = TextView(this).apply {
        setTextColor(Color.parseColor("#E5E7EB"))
        textSize = 13f
        setPadding(0, 0, 0, dp(4))
    }

    private fun makeSeekBar(maxValue: Int, onChange: (Int) -> Unit): SeekBar = SeekBar(this).apply {
        max = maxValue
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) onChange(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun updateWidthLabel(value: Int) {
        val pos = Prefs.getPosition(this)
        widthLabel.text = if (pos == HandlePosition.FULL_TOP) {
            "Width: FULL (auto)"
        } else {
            "Width: ${value}dp"
        }
    }

    private fun selectPosition(pos: HandlePosition) {
        Prefs.setPosition(this, pos)
        val screenHeightDp = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).toInt()
        val twoThirdsDp = (screenHeightDp * 0.66f).toInt().coerceIn(200, 800)

        when (pos) {
            HandlePosition.FULL_TOP -> {
                Prefs.setHeightDp(this, 36)
                Prefs.setOffsetDp(this, 0)
            }
            HandlePosition.BOTH_EDGES -> {
                Prefs.setWidthDp(this, 26)
                Prefs.setHeightDp(this, twoThirdsDp)
                Prefs.setOffsetDp(this, 0)
            }
            HandlePosition.TOP -> {
                Prefs.setWidthDp(this, 160)
                Prefs.setHeightDp(this, 32)
                Prefs.setOffsetDp(this, 0)
            }
            HandlePosition.LEFT, HandlePosition.RIGHT -> {
                Prefs.setWidthDp(this, 26)
                Prefs.setHeightDp(this, twoThirdsDp)
                Prefs.setOffsetDp(this, 0)
            }
        }
        syncSlidersFromPrefs()
        OverlayHandleService.update(this)
    }

    private fun syncSlidersFromPrefs() {
        val w = Prefs.getWidthDp(this)
        val h = Prefs.getHeightDp(this)
        val off = Prefs.getOffsetDp(this)
        val op = Prefs.getOpacity(this)

        widthSeek.progress = (w - 10).coerceIn(0, 290)
        widthSeek.isEnabled = Prefs.getPosition(this) != HandlePosition.FULL_TOP
        updateWidthLabel(w)

        heightSeek.progress = (h - 12).coerceIn(0, 788)
        heightLabel.text = "Height: ${h}dp"

        offsetSeek.progress = off.coerceIn(0, 300)
        offsetLabel.text = "Edge Offset: ${off}dp"

        opacitySeek.progress = op.coerceIn(0, 100)
        opacityLabel.text = if (op == 0) "Opacity: 0% (invisible)" else "Opacity: $op%"

        updatePosButtons()
    }

    private fun updatePosButtons() {
        val pos = Prefs.getPosition(this)
        posFullTopBtn.background = if (pos == HandlePosition.FULL_TOP) pillDrawable(redColor) else pillDrawable(btnBgColor, borderColor)
        posBothEdgesBtn.background = if (pos == HandlePosition.BOTH_EDGES) pillDrawable(redColor) else pillDrawable(btnBgColor, borderColor)
        posTopBtn.background = if (pos == HandlePosition.TOP) pillDrawable(redColor) else pillDrawable(btnBgColor, borderColor)
        posLeftBtn.background = if (pos == HandlePosition.LEFT) pillDrawable(redColor) else pillDrawable(btnBgColor, borderColor)
        posRightBtn.background = if (pos == HandlePosition.RIGHT) pillDrawable(redColor) else pillDrawable(btnBgColor, borderColor)
    }

    private fun onToggleOverlay() {
        if (OverlayHandleService.isRunning) {
            OverlayHandleService.stop(this)
            toggleBtn.postDelayed({ refreshStatus() }, 200)
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Enable 'Display over other apps' first (Step 1)", Toast.LENGTH_SHORT).show()
            return
        }
        if (!QuickSwipeAccessibilityService.isEnabledInSettings(this)) {
            Toast.makeText(this, "Enable QuickSwipe in Accessibility Settings (Step 2)", Toast.LENGTH_SHORT).show()
            return
        }

        OverlayHandleService.start(this)
        toggleBtn.postDelayed({ refreshStatus() }, 250)
    }

    private fun refreshStatus() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasA11y = QuickSwipeAccessibilityService.isConnected() ||
            QuickSwipeAccessibilityService.isEnabledInSettings(this)
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val hasBattery = pm.isIgnoringBatteryOptimizations(packageName)

        overlayBadge.text = if (hasOverlay) "OVERLAY ✓" else "OVERLAY ✕"
        overlayBadge.background = badgeDrawable(hasOverlay)

        a11yBadge.text = if (hasA11y) "A11Y ✓" else "A11Y ✕"
        a11yBadge.background = badgeDrawable(hasA11y)

        batteryBadge.text = if (hasBattery) "BATTERY ✓" else "BATTERY !"
        batteryBadge.background = badgeDrawable(hasBattery)

        val running = OverlayHandleService.isRunning
        toggleBtn.text = if (running) "STOP OVERLAY" else "START OVERLAY"
        toggleBtn.background = if (running) pillDrawable(btnBgColor, redColor) else pillDrawable(redColor)
    }

    private fun startActivitySafe(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {
                Toast.makeText(this, "Could not open Settings screen", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
