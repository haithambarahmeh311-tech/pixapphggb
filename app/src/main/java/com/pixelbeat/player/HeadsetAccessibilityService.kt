package com.pixelbeat.player

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class HeadsetAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var activeInstance: HeadsetAccessibilityService? = null
            private set
    }

    private var consumedDownKeyCode: Int = -1

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        serviceInfo = serviceInfo?.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!HeadsetLockHelper.isHeadsetButtonKey(event.keyCode)) {
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val triggeredLock = HeadsetLockHelper.registerPress(
                context = this,
                eventTimeMs = event.eventTime,
                accessibilityService = this
            )
            if (triggeredLock) {
                consumedDownKeyCode = event.keyCode
                return true
            }
            return false
        }

        if (event.action == KeyEvent.ACTION_UP && event.keyCode == consumedDownKeyCode) {
            consumedDownKeyCode = -1
            return true
        }

        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Only key event filtering is used for 4x headset lock
    }

    override fun onInterrupt() {
        // Safe no-op
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }
}
