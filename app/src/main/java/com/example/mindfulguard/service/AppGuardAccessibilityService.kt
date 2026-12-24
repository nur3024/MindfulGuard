package com.example.mindfulguard.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.example.mindfulguard.InterceptionActivity
import com.example.mindfulguard.MindfulGuardApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class AppGuardAccessibilityService : AccessibilityService() {
    private val repository by lazy { (application as MindfulGuardApplication).settingsRepository }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val sessionCheck = Runnable { checkSession() }

    /** The app the user is currently in. Our own pause popup does not count as leaving it. */
    private var foregroundPackage: String? = null
    private var receiverRegistered = false

    // Handler time stands still while the device sleeps, so re-check when the user comes back.
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = checkSession()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (receiverRegistered) return
        receiverRegistered = true
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_ON) },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        // A session starts (or is extended) by writing a new cooldown.
        scope.launch {
            repository.settings
                .map { it.cooldowns }
                .distinctUntilChanged()
                .collect { scheduleSessionEnd() }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        if (packageName == this.packageName && className == InterceptionActivity::class.java.name) return

        val snapshot = repository.getSnapshot()
        val isGuarded = packageName != this.packageName &&
            packageName !in IGNORED_PACKAGES &&
            packageName in snapshot.monitoredPackages
        val stayedInApp = foregroundPackage == packageName

        // Keyboards, toasts and the notification shade also send events; only a real screen
        // means the user moved to another app.
        if (!stayedInApp && (isGuarded || isActivity(packageName, className))) {
            foregroundPackage = packageName
            scheduleSessionEnd()
        }

        if (!isGuarded) return
        if (System.currentTimeMillis() <= (snapshot.cooldowns[packageName] ?: 0L)) return
        intercept(
            packageName,
            sessionEnded = stayedInApp && repository.lastSessionMinutes(packageName) > 0
        )
    }

    /** Arms a single callback for the session in the foreground app. No polling. */
    private fun scheduleSessionEnd() {
        handler.removeCallbacks(sessionCheck)
        val expiry = repository.settings.value.cooldowns[foregroundPackage ?: return] ?: return
        val remaining = expiry - System.currentTimeMillis()
        if (remaining >= 0) handler.postDelayed(sessionCheck, remaining + 1)
    }

    private fun checkSession() {
        val packageName = foregroundPackage ?: return
        val snapshot = repository.settings.value
        val expiry = snapshot.cooldowns[packageName] ?: return
        if (packageName !in snapshot.monitoredPackages) return
        if (System.currentTimeMillis() <= expiry) {
            scheduleSessionEnd()
            return
        }
        // Screen off or locked: screenReceiver checks again once the user returns.
        if (!getSystemService(PowerManager::class.java).isInteractive) return
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        intercept(packageName, sessionEnded = true)
    }

    private fun intercept(packageName: String, sessionEnded: Boolean) {
        handler.removeCallbacks(sessionCheck)
        startActivity(
            Intent(this, InterceptionActivity::class.java)
                .putExtra(InterceptionActivity.EXTRA_PACKAGE_NAME, packageName)
                .putExtra(InterceptionActivity.EXTRA_SESSION_ENDED, sessionEnded)
                .putExtra(
                    InterceptionActivity.EXTRA_SESSION_MINUTES,
                    repository.lastSessionMinutes(packageName)
                )
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
        )
    }

    private fun isActivity(packageName: String, className: String?): Boolean {
        if (className == null) return false
        return runCatching {
            packageManager.getActivityInfo(ComponentName(packageName, className), 0)
        }.isSuccess
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(sessionCheck)
        scope.cancel()
        if (receiverRegistered) unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    private companion object {
        val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.sec.android.app.launcher",
            "com.google.android.apps.nexuslauncher"
        )
    }
}
