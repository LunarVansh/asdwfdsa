package com.wavetech.launcher

import android.content.Context
import android.content.SharedPreferences

/** Tiny wrapper around SharedPreferences so settings survive restarts. */
class Prefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("wave_prefs", Context.MODE_PRIVATE)

    var lightTheme: Boolean
        get() = sp.getBoolean("light_theme", false)
        set(value) = sp.edit().putBoolean("light_theme", value).apply()

    var wallpaperPreset: Int
        get() = sp.getInt("wallpaper_preset", 0)
        set(value) = sp.edit().putInt("wallpaper_preset", value).apply()

    var useCustomImage: Boolean
        get() = sp.getBoolean("use_custom_image", false)
        set(value) = sp.edit().putBoolean("use_custom_image", value).apply()

    var dockInitialized: Boolean
        get() = sp.getBoolean("dock_initialized", false)
        set(value) = sp.edit().putBoolean("dock_initialized", value).apply()

    /** Dock entries stored as flattened ComponentName strings. */
    var dock: List<String>
        get() = (sp.getString("dock", "") ?: "").split("|").filter { it.isNotBlank() }
        set(value) = sp.edit().putString("dock", value.joinToString("|")).apply()

    companion object {
        const val MAX_DOCK = 5
    }
}
