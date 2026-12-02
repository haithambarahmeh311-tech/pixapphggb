package com.pixelbeat.player

import android.accessibilityservice.AccessibilityService
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.KeyEvent
import android.widget.Toast

object HeadsetLockHelper {

    private const val REQUIRED_PRESSES = 4
    private const val MAX_TAP_GAP_MS = 650L

    private var pressCount = 0
    private var lastPressElapsedMs = 0L
    private var lastEventTimeMs = -1L

    private val mainHandler = Handler(Looper.getMainLooper())

    fun isHeadsetButtonKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_HEADSETHOOK ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE
    }

    @Synchronized
    fun registerPress(
        context: Context,
        eventTimeMs: Long,
        accessibilityService: AccessibilityService? = null
    ): Boolean {
        // Avoid double-counting if both AccessibilityService and Activity see the same KeyEvent
        if (eventTimeMs > 0L && eventTimeMs == lastEventTimeMs) {
            return false
        }
        lastEventTimeMs = eventTimeMs

        val now = SystemClock.elapsedRealtime()
        if (now - lastPressElapsedMs > MAX_TAP_GAP_MS) {
            pressCount = 1
        } else {
            pressCount += 1
        }
        lastPressElapsedMs = now

        if (pressCount >= REQUIRED_PRESSES) {
            pressCount = 0
            lastPressElapsedMs = 0L
            lockScreen(context.applicationContext, accessibilityService)
            return true
        }
        return false
    }

    fun lockScreen(
        context: Context,
        accessibilityService: AccessibilityService? = null
    ): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val adminComponent = adminComponentName(context)
        if (dpm != null && dpm.isAdminActive(adminComponent)) {
            dpm.lockNow()
            return true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val service = accessibilityService ?: HeadsetAccessibilityService.activeInstance
            if (service != null) {
                return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            }
        }

        mainHandler.post {
            Toast.makeText(
                context,
                context.getString(R.string.headset_lock_toast_missing_admin),
                Toast.LENGTH_SHORT
            ).show()
        }
        return false
    }

    fun adminComponentName(context: Context): ComponentName {
        return ComponentName(context, PixelDeviceAdminReceiver::class.java)
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return dpm.isAdminActive(adminComponentName(context))
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, HeadsetAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val component = ComponentName.unflattenFromString(splitter.next())
            if (component == expected) {
                return true
            }
        }
        return false
    }

    fun canLockScreen(context: Context): Boolean {
        return isDeviceAdminActive(context) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isAccessibilityServiceEnabled(context))
    }

    fun isFullyArmed(context: Context): Boolean {
        return canLockScreen(context) && isAccessibilityServiceEnabled(context)
    }
}
