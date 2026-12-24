package com.example.mindfulguard.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.mindfulguard.InterceptionActivity
import com.example.mindfulguard.MindfulGuardApplication

class AppGuardAccessibilityService : AccessibilityService() {
    private val repository by lazy { (application as MindfulGuardApplication).settingsRepository }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName || packageName in IGNORED_PACKAGES) return

        val snapshot = repository.getSnapshot()
        if (packageName !in snapshot.monitoredPackages) return
        if (System.currentTimeMillis() <= (snapshot.cooldowns[packageName] ?: 0L)) return

        startActivity(
            Intent(this, InterceptionActivity::class.java)
                .putExtra(InterceptionActivity.EXTRA_PACKAGE_NAME, packageName)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
        )
    }

    override fun onInterrupt() = Unit

    private companion object {
        val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.sec.android.app.launcher",
            "com.google.android.apps.nexuslauncher"
        )
    }
}
