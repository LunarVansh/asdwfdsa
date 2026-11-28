package com.wavetech.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * Wave Launcher home screen + app drawer.
 * Registered in the manifest with MAIN / HOME / DEFAULT so Android lists it as a Home app.
 */
@Suppress("DEPRECATION")
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var palette: Palette

    private lateinit var root: FrameLayout
    private lateinit var waveView: WaveBackgroundView
    private lateinit var wallpaperImage: ImageView
    private lateinit var scrim: View
    private lateinit var homePanel: LinearLayout
    private lateinit var clock: TextClock
    private lateinit var dateText: TextClock
    private lateinit var searchBar: LinearLayout
    private lateinit var searchIcon: ImageView
    private lateinit var searchHint: TextView
    private lateinit var settingsButton: ImageView
    private lateinit var dock: LinearLayout
    private lateinit var drawerPanel: LinearLayout
    private lateinit var drawerSearchWrap: LinearLayout
    private lateinit var drawerSearchIcon: ImageView
    private lateinit var drawerSearch: EditText
    private lateinit var drawerClear: ImageView
    private lateinit var appGrid: GridView
    private lateinit var emptyText: TextView
    private lateinit var adapter: AppGridAdapter
    private lateinit var gestureDetector: GestureDetector

    private var apps: List<AppInfo> = emptyList()
    private var shown: List<AppInfo> = emptyList()
    private var drawerOpen = false
    private var wallpaperStamp = -1L

    private val ui = Handler(Looper.getMainLooper())
    private val reloadApps = Runnable { loadApps() }
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            ui.removeCallbacks(reloadApps)
            ui.postDelayed(reloadApps, 400)
        }
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_main)
        bindViews()

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        adapter = AppGridAdapter(this)
        appGrid.adapter = adapter
        appGrid.setOnItemClickListener { _, view, position, _ ->
            shown.getOrNull(position)?.let { launch(it, view) }
        }
        appGrid.setOnItemLongClickListener { _, _, position, _ ->
            shown.getOrNull(position)?.let { showAppMenu(it) }
            true
        }

        searchBar.setOnClickListener { openDrawer(true) }
        settingsButton.setOnClickListener { openSettings() }
        drawerClear.setOnClickListener {
            if (drawerSearch.text.isNullOrEmpty()) closeDrawer(true) else drawerSearch.setText("")
        }
        drawerSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        drawerSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE
            ) {
                shown.firstOrNull()?.let { launch(it, null) }
                true
            } else {
                false
            }
        }

        // Swipe up = open drawer, long-press = settings.
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val dy = e2.y - e1.y
                if (dy < -dp(80) && abs(velocityY) > 600f && abs(velocityY) > abs(velocityX)) {
                    openDrawer(false)
                    return true
                }
                return false
            }

            override fun onLongPress(e: MotionEvent) {
                openSettings()
            }
        })
        homePanel.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        // Safe areas: status bar, navigation bar, cut-outs and the on-screen keyboard.
        root.setOnApplyWindowInsetsListener { _, insets ->
            val l = insets.systemWindowInsetLeft
            val t = insets.systemWindowInsetTop
            val r = insets.systemWindowInsetRight
            val b = insets.systemWindowInsetBottom
            homePanel.setPadding(l + dp(20), t + dp(12), r + dp(20), b + dp(16))
            drawerPanel.setPadding(l + dp(16), t + dp(12), r + dp(16), b + dp(8))
            insets
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, filter)

        applyTheme()
        applyLayoutForConfig()
        AppRepository.cache?.let { onApps(it) }
        loadApps()
    }

    override fun onStart() {
        super.onStart()
        waveView.start()
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        applyLayoutForConfig()
        refreshDock()
        applyFilter(drawerSearch.text?.toString().orEmpty())
        if (!drawerOpen) {
            homePanel.visibility = View.VISIBLE
            homePanel.alpha = 1f
            homePanel.scaleX = 1f
            homePanel.scaleY = 1f
        }
    }

    override fun onStop() {
        waveView.stop()
        super.onStop()
    }

    override fun onDestroy() {
        ui.removeCallbacks(reloadApps)
        try {
            unregisterReceiver(packageReceiver)
        } catch (ignored: IllegalArgumentException) {
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Home button pressed while we are already the foreground launcher.
        if (intent != null && Intent.ACTION_MAIN == intent.action && intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (drawerOpen) closeDrawer(true)
        }
    }

    override fun onBackPressed() {
        // A launcher never finishes: back only closes the drawer.
        if (drawerOpen) closeDrawer(true)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyLayoutForConfig()
        refreshDock()
        root.requestApplyInsets()
    }

    // ------------------------------------------------------------------ setup

    private fun bindViews() {
        root = findViewById(R.id.root)
        waveView = findViewById(R.id.waveView)
        wallpaperImage = findViewById(R.id.wallpaperImage)
        scrim = findViewById(R.id.scrim)
        homePanel = findViewById(R.id.homePanel)
        clock = findViewById(R.id.clock)
        dateText = findViewById(R.id.dateText)
        searchBar = findViewById(R.id.searchBar)
        searchIcon = findViewById(R.id.searchIcon)
        searchHint = findViewById(R.id.searchHint)
        settingsButton = findViewById(R.id.settingsButton)
        dock = findViewById(R.id.dock)
        drawerPanel = findViewById(R.id.drawerPanel)
        drawerSearchWrap = findViewById(R.id.drawerSearchWrap)
        drawerSearchIcon = findViewById(R.id.drawerSearchIcon)
        drawerSearch = findViewById(R.id.drawerSearch)
        drawerClear = findViewById(R.id.drawerClear)
        appGrid = findViewById(R.id.appGrid)
        emptyText = findViewById(R.id.emptyText)
    }

    private fun applyTheme() {
        palette = WaveTheme.palette(prefs.lightTheme, prefs.wallpaperPreset)
        val p = palette

        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULL_SCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (p.light) {
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.decorView.systemUiVisibility = flags

        val useImage = prefs.useCustomImage && WaveTheme.wallpaperFile(this).exists()
        waveView.setPalette(p.bg, p.accent, !useImage)
        if (useImage) {
            wallpaperImage.visibility = View.VISIBLE
            loadWallpaperImage()
        } else {
            wallpaperImage.visibility = View.GONE
        }
        scrim.setBackgroundColor(if (useImage) p.imageScrim else Color.TRANSPARENT)

        clock.setTextColor(p.text)
        dateText.setTextColor(p.textSecondary)
        searchBar.background = WaveTheme.glass(this, p, 26)
        searchHint.setTextColor(p.textSecondary)
        searchIcon.setColorFilter(p.textSecondary)
        settingsButton.setColorFilter(p.text)
        settingsButton.background = WaveTheme.glass(this, p, 22, oval = true)
        dock.background = WaveTheme.glass(this, p, 30)
        dock.setPadding(dp(10), dp(10), dp(10), dp(10))

        drawerPanel.setBackgroundColor(p.drawerScrim)
        drawerSearchWrap.background = WaveTheme.glass(this, p, 26)
        drawerSearchIcon.setColorFilter(p.textSecondary)
        drawerClear.setColorFilter(p.textSecondary)
        drawerSearch.setTextColor(p.text)
        drawerSearch.setHintTextColor(p.textSecondary)
        emptyText.setTextColor(p.textSecondary)
        adapter.setPalette(p)
    }

    private fun loadWallpaperImage() {
        val file = WaveTheme.wallpaperFile(this)
        val stamp = file.lastModified()
        if (stamp == wallpaperStamp && wallpaperImage.drawable != null) return
        wallpaperStamp = stamp
        val dm = resources.displayMetrics
        val maxDim = maxOf(dm.widthPixels, dm.heightPixels)
        Thread {
            val bmp = WaveTheme.decodeSampled(file.absolutePath, maxDim)
            runOnUiThread {
                if (!isDestroyed && bmp != null) wallpaperImage.setImageBitmap(bmp)
            }
        }.start()
    }

    private fun applyLayoutForConfig() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        clock.textSize = if (landscape) 60f else 84f
        val dm = resources.displayMetrics
        val width = min(dm.widthPixels - dp(40), dp(560))
        val lp = searchBar.layoutParams as LinearLayout.LayoutParams
        lp.width = width
        lp.gravity = Gravity.CENTER_HORIZONTAL
        searchBar.layoutParams = lp
    }

    // ------------------------------------------------------------------ apps

    private fun loadApps() {
        AppRepository.load(this) { list ->
            if (!isDestroyed) onApps(list)
        }
    }

    private fun onApps(list: List<AppInfo>) {
        apps = list
        if (!prefs.dockInitialized && list.isNotEmpty()) {
            prefs.dock = AppRepository.defaultDock(this, list)
            prefs.dockInitialized = true
        }
        refreshDock()
        applyFilter(drawerSearch.text?.toString().orEmpty())
    }

    private fun applyFilter(query: String) {
        val q = query.trim().lowercase(Locale.getDefault())
        shown = if (q.isEmpty()) {
            apps
        } else {
            apps.filter { it.label.lowercase(Locale.getDefault()).contains(q) }
                .sortedBy { if (it.label.lowercase(Locale.getDefault()).startsWith(q)) 0 else 1 }
        }
        adapter.submit(shown)
        if (shown.isEmpty()) {
            emptyText.visibility = View.VISIBLE
            emptyText.text = if (q.isEmpty()) {
                getString(R.string.no_apps)
            } else {
                getString(R.string.no_results, query.trim())
            }
        } else {
            emptyText.visibility = View.GONE
        }
    }

    private fun currentDockApps(): List<AppInfo> {
        val byKey = apps.associateBy { it.key }
        return prefs.dock.mapNotNull { byKey[it] }.take(Prefs.MAX_DOCK)
    }

    private fun refreshDock() {
        val p = palette
        dock.removeAllViews()
        val dockApps = currentDockApps()
        val count = dockApps.size + 1
        val available = resources.displayMetrics.widthPixels - dp(40) - dp(28)
        val tile = min(dp(58), available / count - dp(8)).coerceAtLeast(dp(36))
        val pad = (tile * 0.17f).toInt()

        for (app in dockApps) {
            val iv = ImageView(this)
            iv.setImageDrawable(app.newIcon())
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            iv.setPadding(pad, pad, pad, pad)
            iv.background = WaveTheme.glass(this, p, 18)
            iv.contentDescription = app.label
            iv.setOnClickListener { launch(app, iv) }
            iv.setOnLongClickListener {
                showAppMenu(app)
                true
            }
            dock.addView(iv, dockParams(tile))
        }

        val more = ImageView(this)
        more.setImageResource(R.drawable.ic_apps)
        more.scaleType = ImageView.ScaleType.FIT_CENTER
        more.setPadding(pad + dp(2), pad + dp(2), pad + dp(2), pad + dp(2))
        more.background = WaveTheme.accentFill(this, p, 18, oval = true)
        more.contentDescription = getString(R.string.open_drawer)
        more.setOnClickListener { openDrawer(false) }
        dock.addView(more, dockParams(tile))
    }

    private fun dockParams(size: Int): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(size, size)
        lp.marginStart = dp(4)
        lp.marginEnd = dp(4)
        return lp
    }

    // ------------------------------------------------------------------ launching

    private fun launch(app: AppInfo, source: View?) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = app.component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        try {
            val options = if (source != null) {
                ActivityOptions.makeScaleUpAnimation(source, 0, 0, source.width, source.height)
            } else {
                null
            }
            startActivity(intent, options?.toBundle())
            if (drawerOpen) closeDrawer(false)
        } catch (e: ActivityNotFoundException) {
            toast(R.string.app_not_found)
            loadApps()
        } catch (e: SecurityException) {
            toast(R.string.cannot_launch)
        }
    }

    private fun showAppMenu(app: AppInfo) {
        val inDock = prefs.dock.contains(app.key)
        val labels = arrayOf(
            getString(if (inDock) R.string.menu_remove_dock else R.string.menu_add_dock),
            getString(R.string.menu_app_info),
            getString(R.string.menu_uninstall)
        )
        AlertDialog.Builder(this, dialogTheme())
            .setTitle(app.label)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> toggleDock(app, inDock)
                    1 -> startSafely(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName))
                    )
                    2 -> startSafely(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName)))
                }
            }
            .show()
    }

    private fun toggleDock(app: AppInfo, inDock: Boolean) {
        val current = prefs.dock
        if (inDock) {
            prefs.dock = current.filter { it != app.key }
        } else {
            if (current.size >= Prefs.MAX_DOCK) {
                toast(R.string.dock_full)
                return
            }
            prefs.dock = current + app.key
        }
        prefs.dockInitialized = true
        refreshDock()
    }

    private fun startSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast(R.string.action_failed)
        } catch (e: SecurityException) {
            toast(R.string.action_failed)
        }
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun dialogTheme(): Int =
        if (palette.light) android.R.style.Theme_Material_Light_Dialog_Alert
        else android.R.style.Theme_Material_Dialog_Alert

    private fun toast(resId: Int) = Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------------------------ drawer

    private fun openDrawer(focusSearch: Boolean) {
        if (drawerOpen) return
        drawerOpen = true
        drawerSearch.setText("")
        appGrid.setSelection(0)

        drawerPanel.animate().cancel()
        drawerPanel.visibility = View.VISIBLE
        drawerPanel.alpha = 0f
        drawerPanel.translationY = dp(48).toFloat()
        drawerPanel.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(280)
            .setInterpolator(DecelerateInterpolator())
            .start()

        homePanel.animate().cancel()
        homePanel.animate()
            .alpha(0f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(220)
            .withEndAction { if (drawerOpen) homePanel.visibility = View.INVISIBLE }
            .start()

        if (focusSearch) {
            drawerSearch.requestFocus()
            drawerSearch.postDelayed({
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(drawerSearch, InputMethodManager.SHOW_IMPLICIT)
            }, 200)
        }
    }

    private fun closeDrawer(animated: Boolean) {
        if (!drawerOpen) return
        drawerOpen = false
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(drawerSearch.windowToken, 0)
        drawerSearch.clearFocus()

        homePanel.animate().cancel()
        drawerPanel.animate().cancel()
        homePanel.visibility = View.VISIBLE

        if (animated) {
            homePanel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240).start()
            drawerPanel.animate()
                .alpha(0f)
                .translationY(dp(48).toFloat())
                .setDuration(220)
                .withEndAction { if (!drawerOpen) drawerPanel.visibility = View.GONE }
                .start()
        } else {
            homePanel.alpha = 1f
            homePanel.scaleX = 1f
            homePanel.scaleY = 1f
            drawerPanel.visibility = View.GONE
        }
    }
}
