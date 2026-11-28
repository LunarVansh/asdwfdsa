package com.wavetech.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import java.text.Collator
import java.util.Locale

/** One launchable activity (an entry in the app drawer). */
class AppInfo(val label: String, val component: ComponentName, val icon: Drawable) {
    val key: String get() = component.flattenToString()
    val packageName: String get() = component.packageName

    /** A fresh drawable instance so the same icon can safely appear in several views. */
    fun newIcon(): Drawable = icon.constantState?.newDrawable()?.mutate() ?: icon
}

/** Discovers installed launchable apps (works with Android 11+ package visibility via <queries>). */
object AppRepository {

    private val main = Handler(Looper.getMainLooper())

    @Volatile
    var cache: List<AppInfo>? = null
        private set

    /** Loads apps on a background thread and delivers the result on the main thread. */
    fun load(context: Context, onDone: (List<AppInfo>) -> Unit) {
        val app = context.applicationContext
        Thread {
            val list = query(app)
            cache = list
            main.post { onDone(list) }
        }.start()
    }

    fun query(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        return pm.queryIntentActivities(intent, 0)
            .mapNotNull { ri ->
                val ai = ri.activityInfo ?: return@mapNotNull null
                if (ai.packageName == context.packageName) return@mapNotNull null
                val label = ri.loadLabel(pm).toString().ifBlank { ai.packageName }
                AppInfo(label, ComponentName(ai.packageName, ai.name), ri.loadIcon(pm))
            }
            .sortedWith(Comparator { a, b -> collator.compare(a.label, b.label) })
    }

    /** Phone, messages, browser and camera apps (when present) make a sensible first dock. */
    fun defaultDock(context: Context, apps: List<AppInfo>): List<String> {
        val pm = context.packageManager
        val probes = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )
        val keys = LinkedHashSet<String>()
        for (probe in probes) {
            val matches = pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            val app = matches
                .map { it.activityInfo.packageName }
                .firstNotNullOfOrNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
                ?: continue
            keys.add(app.key)
        }
        if (keys.isEmpty()) {
            apps.take(4).forEach { keys.add(it.key) }
        }
        return keys.take(Prefs.MAX_DOCK)
    }
}
