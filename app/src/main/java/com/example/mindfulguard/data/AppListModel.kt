package com.example.mindfulguard.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.graphics.drawable.Drawable

data class LaunchableApp(
    val name: String,
    val packageName: String,
    val icon: Drawable
)

object AppListModel {
    fun loadLaunchableApps(context: Context): List<LaunchableApp> {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        if (launcherApps != null) {
            return launcherApps.getActivityList(null, Process.myUserHandle())
                .map { activity ->
                    LaunchableApp(
                        name = activity.label.toString(),
                        packageName = activity.componentName.packageName,
                        icon = activity.getBadgedIcon(0)
                    )
                }
                .sortedBy { it.name.lowercase() }
        }

        val packageManager = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launcherIntent, 0)
            .map { info ->
                LaunchableApp(
                    name = info.loadLabel(packageManager).toString(),
                    packageName = info.activityInfo.packageName,
                    icon = info.loadIcon(packageManager)
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}
