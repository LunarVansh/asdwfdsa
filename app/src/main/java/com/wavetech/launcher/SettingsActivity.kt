package com.wavetech.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max

/** Launcher settings: theme, wallpaper, dock apps and default-launcher shortcut. */
@Suppress("DEPRECATION")
class SettingsActivity : Activity() {

    companion object {
        private const val REQ_IMAGE = 4101
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }

    private lateinit var prefs: Prefs
    private lateinit var palette: Palette
    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout

    private var dockRow: LinearLayout? = null
    private var defaultStatus: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        build()
    }

    override fun onResume() {
        super.onResume()
        updateDefaultStatus()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    // ------------------------------------------------------------------ layout

    private fun build() {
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

        val rootLayout = FrameLayout(this)
        rootLayout.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, p.bg)

        scroll = ScrollView(this)
        scroll.clipToPadding = false
        scroll.isVerticalScrollBarEnabled = false
        content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL

        val wide = resources.displayMetrics.widthPixels > dp(700)
        scroll.addView(
            content,
            FrameLayout.LayoutParams(if (wide) dp(640) else MATCH, WRAP, Gravity.CENTER_HORIZONTAL)
        )
        rootLayout.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        rootLayout.setOnApplyWindowInsetsListener { _, insets ->
            scroll.setPadding(
                insets.systemWindowInsetLeft + dp(16),
                insets.systemWindowInsetTop + dp(8),
                insets.systemWindowInsetRight + dp(16),
                insets.systemWindowInsetBottom + dp(24)
            )
            insets
        }
        setContentView(rootLayout)
        populate()
    }

    private fun rebuild() {
        window.decorView.post { if (!isDestroyed) build() }
    }

    private fun populate() {
        dockRow = null
        defaultStatus = null
        content.removeAllViews()
        addHeader()
        addAppearanceCard()
        addWallpaperCard()
        addDockCard()
        addDefaultCard()
        addAboutCard()
    }

    private fun addHeader() {
        val p = palette
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val back = ImageView(this)
        back.setImageResource(R.drawable.ic_back)
        back.setColorFilter(p.text)
        back.setPadding(dp(10), dp(10), dp(10), dp(10))
        back.background = WaveTheme.glass(this, p, 22, oval = true)
        back.contentDescription = getString(R.string.back)
        back.setOnClickListener { finish() }
        row.addView(back, LinearLayout.LayoutParams(dp(44), dp(44)))

        val title = TextView(this)
        title.text = getString(R.string.settings_title)
        title.textSize = 26f
        title.setTextColor(p.text)
        title.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val tlp = LinearLayout.LayoutParams(WRAP, WRAP)
        tlp.marginStart = dp(14)
        row.addView(title, tlp)

        content.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    // ------------------------------------------------------------------ cards

    private fun addAppearanceCard() {
        val card = card(R.string.appearance)
        card.addView(body(R.string.appearance_desc))

        val sw = Switch(this)
        sw.text = getString(R.string.light_theme)
        sw.textSize = 16f
        sw.setTextColor(palette.text)
        sw.isChecked = prefs.lightTheme
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.lightTheme = checked
            rebuild()
        }
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(12)
        card.addView(sw, lp)
    }

    private fun addWallpaperCard() {
        val card = card(R.string.wallpaper)
        card.addView(body(R.string.wallpaper_desc))

        val customActive = prefs.useCustomImage && WaveTheme.wallpaperFile(this).exists()
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (i in 0 until WaveTheme.PRESET_COUNT) {
            val selected = !customActive && prefs.wallpaperPreset == i
            val swatch = View(this)
            val d = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                WaveTheme.palette(prefs.lightTheme, i).bg
            )
            d.cornerRadius = dp(14).toFloat()
            d.setStroke(
                if (selected) dp(3) else dp(1),
                if (selected) palette.accent else palette.glassStroke
            )
            swatch.background = d
            swatch.contentDescription = WaveTheme.presetNames[i]
            swatch.setOnClickListener {
                prefs.wallpaperPreset = i
                prefs.useCustomImage = false
                rebuild()
            }
            val lp = LinearLayout.LayoutParams(0, dp(64), 1f)
            lp.marginStart = if (i == 0) 0 else dp(10)
            row.addView(swatch, lp)
        }
        val rowLp = LinearLayout.LayoutParams(MATCH, WRAP)
        rowLp.topMargin = dp(14)
        card.addView(row, rowLp)

        if (customActive) {
            val note = body(R.string.wallpaper_in_use)
            (note.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
            card.addView(note)
        }

        addButton(card, R.string.wallpaper_choose, true) { pickImage() }

        val saved = WaveTheme.wallpaperFile(this).exists()
        if (saved && !customActive) {
            addButton(card, R.string.wallpaper_use_saved, false) {
                prefs.useCustomImage = true
                rebuild()
            }
        }
        if (saved) {
            addButton(card, R.string.wallpaper_remove, false) {
                WaveTheme.wallpaperFile(this).delete()
                prefs.useCustomImage = false
                rebuild()
            }
        }
    }

    private fun addDockCard() {
        val card = card(R.string.dock)
        card.addView(body(R.string.dock_desc))

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val rowLp = LinearLayout.LayoutParams(MATCH, WRAP)
        rowLp.topMargin = dp(14)
        card.addView(row, rowLp)
        dockRow = row
        withApps { apps -> fillDockRow(apps) }

        addButton(card, R.string.dock_customize, true) { withApps { apps -> showDockDialog(apps) } }
        addButton(card, R.string.dock_reset, false) {
            withApps { apps ->
                prefs.dock = AppRepository.defaultDock(this, apps)
                prefs.dockInitialized = true
                fillDockRow(apps)
            }
        }
    }

    private fun addDefaultCard() {
        val card = card(R.string.default_launcher)
        val status = body(R.string.default_no)
        card.addView(status)
        defaultStatus = status
        updateDefaultStatus()
        addButton(card, R.string.default_open, true) {
            try {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (e2: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.action_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun addAboutCard() {
        val card = card(R.string.about)
        card.addView(body(R.string.about_desc))
        addButton(card, R.string.about_button, false) {
            val text = try {
                assets.open("about.txt").bufferedReader().use { it.readText() }
            } catch (e: IOException) {
                getString(R.string.about_desc)
            }
            AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.about_button)
                .setMessage(text)
                .setPositiveButton(R.string.close, null)
                .show()
        }
    }

    // ------------------------------------------------------------------ dock

    private fun withApps(action: (List<AppInfo>) -> Unit) {
        val cached = AppRepository.cache
        if (cached != null) {
            action(cached)
        } else {
            AppRepository.load(this) { list -> if (!isDestroyed) action(list) }
        }
    }

    private fun fillDockRow(apps: List<AppInfo>) {
        val row = dockRow ?: return
        row.removeAllViews()
        val byKey = apps.associateBy { it.key }
        val items = prefs.dock.mapNotNull { byKey[it] }.take(Prefs.MAX_DOCK)
        if (items.isEmpty()) {
            val empty = TextView(this)
            empty.text = getString(R.string.dock_none)
            empty.textSize = 14f
            empty.setTextColor(palette.textSecondary)
            row.addView(empty)
            return
        }
        for (app in items) {
            val iv = ImageView(this)
            iv.setImageDrawable(app.newIcon())
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            iv.setPadding(dp(8), dp(8), dp(8), dp(8))
            iv.background = WaveTheme.glass(this, palette, 14)
            iv.contentDescription = app.label
            val lp = LinearLayout.LayoutParams(dp(48), dp(48))
            lp.marginEnd = dp(8)
            row.addView(iv, lp)
        }
    }

    private fun showDockDialog(apps: List<AppInfo>) {
        if (apps.isEmpty()) {
            Toast.makeText(this, R.string.no_apps, Toast.LENGTH_SHORT).show()
            return
        }
        val currentKeys = prefs.dock
        val labels = Array(apps.size) { apps[it].label }
        val checked = BooleanArray(apps.size) { currentKeys.contains(apps[it].key) }

        val dialog = AlertDialog.Builder(this, dialogTheme())
            .setTitle(R.string.dock_dialog_title)
            .setMultiChoiceItems(labels, checked) { dlg, which, isChecked ->
                if (isChecked && checked.count { it } > Prefs.MAX_DOCK) {
                    checked[which] = false
                    (dlg as AlertDialog).listView.setItemChecked(which, false)
                    Toast.makeText(this, R.string.dock_full, Toast.LENGTH_SHORT).show()
                }
            }
            .setPositiveButton(R.string.save) { _, _ ->
                val selected = apps.indices.filter { checked[it] }.map { apps[it].key }
                val kept = currentKeys.filter { selected.contains(it) }
                val added = selected.filter { !currentKeys.contains(it) }
                prefs.dock = (kept + added).take(Prefs.MAX_DOCK)
                prefs.dockInitialized = true
                fillDockRow(apps)
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()
    }

    // ------------------------------------------------------------------ default launcher

    private fun isDefaultHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName == packageName
    }

    private fun updateDefaultStatus() {
        defaultStatus?.text = getString(if (isDefaultHome()) R.string.default_yes else R.string.default_no)
    }

    // ------------------------------------------------------------------ wallpaper import

    private fun pickImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "image/*"
        try {
            startActivityForResult(intent, REQ_IMAGE)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.action_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            importWallpaper(uri)
        }
    }

    private fun importWallpaper(uri: Uri) {
        Toast.makeText(this, R.string.wallpaper_applying, Toast.LENGTH_SHORT).show()
        val dm = resources.displayMetrics
        val target = max(dm.widthPixels, dm.heightPixels)
        val out = WaveTheme.wallpaperFile(this)
        val tmp = File(cacheDir, "wallpaper_import.tmp")

        Thread {
            var ok = false
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IOException("Cannot open image")

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                var bmp: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: throw IOException("Cannot decode image")

                // Respect the photo's EXIF rotation.
                tmp.writeBytes(bytes)
                val orientation = ExifInterface(tmp.absolutePath)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                val matrix = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                }
                if (!matrix.isIdentity) {
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                }
                FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                ok = true
            } catch (t: Throwable) {
                ok = false
            } finally {
                tmp.delete()
            }
            runOnUiThread {
                if (!isDestroyed) {
                    if (ok) {
                        prefs.useCustomImage = true
                        rebuild()
                    } else {
                        Toast.makeText(this, R.string.wallpaper_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    // ------------------------------------------------------------------ small UI helpers

    private fun dialogTheme(): Int =
        if (palette.light) android.R.style.Theme_Material_Light_Dialog_Alert
        else android.R.style.Theme_Material_Dialog_Alert

    private fun card(titleRes: Int): LinearLayout {
        val p = palette
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = WaveTheme.glass(this, p, 22)
        c.setPadding(dp(18), dp(16), dp(18), dp(18))

        val heading = TextView(this)
        heading.text = getString(titleRes).uppercase()
        heading.textSize = 13f
        heading.letterSpacing = 0.08f
        heading.setTextColor(p.accent)
        heading.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        c.addView(heading)

        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(14)
        content.addView(c, lp)
        return c
    }

    private fun body(textRes: Int): TextView {
        val t = TextView(this)
        t.text = getString(textRes)
        t.textSize = 14f
        t.setTextColor(palette.textSecondary)
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(8)
        t.layoutParams = lp
        return t
    }

    private fun addButton(card: LinearLayout, textRes: Int, primary: Boolean, onClick: () -> Unit) {
        val b = TextView(this)
        b.text = getString(textRes)
        b.textSize = 15f
        b.gravity = Gravity.CENTER
        b.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        b.setTextColor(if (primary) Color.WHITE else palette.text)
        b.background = if (primary) {
            WaveTheme.accentFill(this, palette, 23)
        } else {
            WaveTheme.glass(this, palette, 23)
        }
        b.isClickable = true
        b.setOnClickListener { onClick() }
        val lp = LinearLayout.LayoutParams(MATCH, dp(46))
        lp.topMargin = dp(12)
        card.addView(b, lp)
    }
}
