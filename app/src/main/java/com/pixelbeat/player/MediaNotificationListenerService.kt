package com.pixelbeat.player

import android.service.notification.NotificationListenerService

/**
 * Required by Android's MediaSessionManager.getActiveSessions(ComponentName)
 * so this app can observe and control active media sessions (such as Anghami)
 * without needing any network or external API access.
 */
class MediaNotificationListenerService : NotificationListenerService()
