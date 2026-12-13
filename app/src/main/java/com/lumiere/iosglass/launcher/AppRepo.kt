package com.lumiere.iosglass.launcher

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.MediaStore
import android.view.View
import android.widget.Toast

data class AppInfo(val label: String, val pkg: String, val component: ComponentName) {
    val key: String get() = component.flattenToString()
}

object AppRepo {
    fun load(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map {
                AppInfo(
                    it.loadLabel(pm).toString(),
                    it.activityInfo.packageName,
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name)
                )
            }
            .distinctBy { it.key }
            .sortedBy { it.label.lowercase() }
    }

    fun icon(ctx: Context, app: AppInfo): Drawable = ctx.packageManager.getActivityIcon(app.component)

    fun launch(ctx: Context, app: AppInfo, source: View?) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            val opts = source?.let {
                ActivityOptions.makeScaleUpAnimation(it, 0, 0, it.width, it.height).toBundle()
            }
            ctx.startActivity(intent, opts)
        } catch (e: Exception) {
            Toast.makeText(ctx, "Can't open ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }
}

/** Picks the dock apps (Phone, Messages, Browser, Camera) from the user's own defaults. */
object DockPicker {
    fun pick(ctx: Context, apps: List<AppInfo>, count: Int = 4): List<AppInfo> {
        val pm = ctx.packageManager
        val probes = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )
        val picked = ArrayList<AppInfo>()
        for (probe in probes) {
            val pkg = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            val app = apps.firstOrNull { it.pkg == pkg }
            if (app != null && app !in picked) picked.add(app)
        }
        for (a in apps) {
            if (picked.size >= count) break
            if (a !in picked) picked.add(a)
        }
        return picked.take(count)
    }
}
