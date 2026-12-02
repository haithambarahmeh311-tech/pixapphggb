package com.pixelbeat.player

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Outline
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    companion object {
        private const val ANGHAMI_PACKAGE = "com.anghami"
        private const val SPRITE_INTERVAL_MS = 3000L
        private const val HUD_REFRESH_MS = 10_000L
    }

    private lateinit var ledMatrixView: LedMatrixView
    private lateinit var pixelStatusHud: PixelStatusHudView
    private lateinit var albumArtView: ImageView
    private lateinit var songTitleText: TextView
    private lateinit var artistNameText: TextView
    private lateinit var permissionButton: Button
    private lateinit var headsetLockButton: Button
    private lateinit var previousButton: ImageButton
    private lateinit var playPauseButton: ImageButton
    private lateinit var nextButton: ImageButton

    private lateinit var mediaSessionManager: MediaSessionManager
    private lateinit var listenerComponent: ComponentName

    private val mainHandler = Handler(Looper.getMainLooper())
    private val artExecutor = Executors.newSingleThreadExecutor()
    private var currentArtRequestId = 0

    private var spriteIndex = 0
    private var timelineStepIndex = 0
    private var isSpriteLoopRunning = false

    private var activeController: MediaController? = null
    private var isCurrentlyPlaying = false
    private var consumedHeadsetKeyCode = -1

    private var batteryPercent = 100
    private var isCharging = false
    private var isHudReceiverRegistered = false

    private val spriteRunnable = object : Runnable {
        override fun run() {
            spriteIndex = (spriteIndex + 1) % PixelArtSprites.ALL.size
            startCurrentSpriteTimeline()
            mainHandler.postDelayed(this, SPRITE_INTERVAL_MS)
        }
    }

    private val frameRunnable = object : Runnable {
        override fun run() {
            val sprite = PixelArtSprites.ALL[spriteIndex]
            if (sprite.timeline.size <= 1) return

            timelineStepIndex = (timelineStepIndex + 1) % sprite.timeline.size
            val step = sprite.timeline[timelineStepIndex]
            ledMatrixView.setFrame(sprite.frames[step.frameIndex], sprite.backgroundColor)
            mainHandler.postDelayed(this, step.durationMs)
        }
    }

    private val hudClockRunnable = object : Runnable {
        override fun run() {
            updateStatusHud()
            mainHandler.postDelayed(this, HUD_REFRESH_MS)
        }
    }

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> parseBatteryIntent(intent)
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> updateStatusHud()
            }
        }
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateTrackMetadata(metadata)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updatePlaybackState(state)
        }

        override fun onSessionDestroyed() {
            refreshActiveMediaSession()
        }
    }

    private val activeSessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            selectPreferredController(controllers)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ensure the phone screen never dims or turns off while this app is open
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContentView(R.layout.activity_main)
        enableImmersiveFullscreen()

        ledMatrixView = findViewById(R.id.ledMatrixView)
        pixelStatusHud = findViewById(R.id.pixelStatusHud)
        albumArtView = findViewById(R.id.albumArtView)
        songTitleText = findViewById(R.id.songTitleText)
        artistNameText = findViewById(R.id.artistNameText)
        permissionButton = findViewById(R.id.permissionButton)
        headsetLockButton = findViewById(R.id.headsetLockButton)
        previousButton = findViewById(R.id.previousButton)
        playPauseButton = findViewById(R.id.playPauseButton)
        nextButton = findViewById(R.id.nextButton)

        setupAlbumArtCorners()
        startCurrentSpriteTimeline()

        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        listenerComponent = ComponentName(this, MediaNotificationListenerService::class.java)

        permissionButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        headsetLockButton.setOnClickListener {
            handleHeadsetLockChipClick()
        }

        previousButton.setOnClickListener {
            activeController?.transportControls?.skipToPrevious()
        }

        playPauseButton.setOnClickListener {
            val controls = activeController?.transportControls ?: return@setOnClickListener
            if (isCurrentlyPlaying) {
                controls.pause()
            } else {
                controls.play()
            }
        }

        nextButton.setOnClickListener {
            activeController?.transportControls?.skipToNext()
        }
    }

    override fun onResume() {
        super.onResume()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableImmersiveFullscreen()
        startSpriteRotation()
        registerStatusHud()
        syncNotificationAccessAndSession()
        syncHeadsetLockStatus()
    }

    override fun onPause() {
        super.onPause()
        stopSpriteRotation()
        unregisterStatusHud()
        detachSessionsListener()
    }

    override fun onDestroy() {
        detachActiveController()
        artExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableImmersiveFullscreen()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (HeadsetLockHelper.isHeadsetButtonKey(event.keyCode)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (HeadsetLockHelper.registerPress(this, event.eventTime)) {
                    consumedHeadsetKeyCode = event.keyCode
                    return true
                }
            } else if (event.action == KeyEvent.ACTION_UP && event.keyCode == consumedHeadsetKeyCode) {
                consumedHeadsetKeyCode = -1
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleHeadsetLockChipClick() {
        val adminActive = HeadsetLockHelper.isDeviceAdminActive(this)
        val accessibilityEnabled = HeadsetLockHelper.isAccessibilityServiceEnabled(this)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P && !adminActive) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(
                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                    HeadsetLockHelper.adminComponentName(this@MainActivity)
                )
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    getString(R.string.device_admin_explanation)
                )
            }
            startActivity(intent)
            return
        }

        if (!accessibilityEnabled) {
            Toast.makeText(
                this,
                getString(R.string.headset_lock_toast_accessibility),
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }

        Toast.makeText(
            this,
            getString(R.string.headset_lock_toast_active),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun syncHeadsetLockStatus() {
        val adminActive = HeadsetLockHelper.isDeviceAdminActive(this)
        val accessibilityEnabled = HeadsetLockHelper.isAccessibilityServiceEnabled(this)
        val needsAdminFirst = Build.VERSION.SDK_INT < Build.VERSION_CODES.P && !adminActive

        when {
            HeadsetLockHelper.isFullyArmed(this) -> {
                headsetLockButton.text = getString(R.string.headset_lock_active)
                headsetLockButton.setTextColor(
                    ContextCompat.getColor(this, R.color.text_secondary)
                )
                headsetLockButton.alpha = 0.78f
            }
            needsAdminFirst -> {
                headsetLockButton.text = getString(R.string.headset_lock_setup_admin)
                headsetLockButton.setTextColor(
                    ContextCompat.getColor(this, R.color.accent_amber)
                )
                headsetLockButton.alpha = 1.0f
            }
            else -> {
                headsetLockButton.text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !adminActive) {
                    getString(R.string.headset_lock_setup_single)
                } else {
                    getString(R.string.headset_lock_setup_accessibility)
                }
                headsetLockButton.setTextColor(
                    ContextCompat.getColor(this, R.color.accent_amber)
                )
                headsetLockButton.alpha = 1.0f
            }
        }
    }

    private fun setupAlbumArtCorners() {
        val radiusPx = 16f * resources.displayMetrics.density
        albumArtView.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
            }
        }
        albumArtView.clipToOutline = true
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun registerStatusHud() {
        if (!isHudReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            val stickyBattery = registerReceiver(statusReceiver, filter)
            if (stickyBattery != null) {
                parseBatteryIntent(stickyBattery)
            }
            isHudReceiverRegistered = true
        }
        updateStatusHud()
        mainHandler.removeCallbacks(hudClockRunnable)
        mainHandler.postDelayed(hudClockRunnable, HUD_REFRESH_MS)
    }

    private fun unregisterStatusHud() {
        mainHandler.removeCallbacks(hudClockRunnable)
        if (isHudReceiverRegistered) {
            try {
                unregisterReceiver(statusReceiver)
            } catch (_: Exception) {
                // Safe no-op
            }
            isHudReceiverRegistered = false
        }
    }

    private fun parseBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) {
            batteryPercent = (level * 100) / scale
        }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        updateStatusHud()
    }

    private fun updateStatusHud() {
        val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm"
        val formattedTime = SimpleDateFormat(pattern, Locale.US).format(Date())
        pixelStatusHud.setStatus(formattedTime, batteryPercent, isCharging)
    }

    private fun startCurrentSpriteTimeline() {
        mainHandler.removeCallbacks(frameRunnable)
        timelineStepIndex = 0
        val sprite = PixelArtSprites.ALL[spriteIndex]
        val firstStep = sprite.timeline.first()
        ledMatrixView.setFrame(sprite.frames[firstStep.frameIndex], sprite.backgroundColor)
        if (sprite.timeline.size > 1) {
            mainHandler.postDelayed(frameRunnable, firstStep.durationMs)
        }
    }

    private fun startSpriteRotation() {
        if (!isSpriteLoopRunning) {
            isSpriteLoopRunning = true
            mainHandler.removeCallbacks(spriteRunnable)
            startCurrentSpriteTimeline()
            mainHandler.postDelayed(spriteRunnable, SPRITE_INTERVAL_MS)
        }
    }

    private fun stopSpriteRotation() {
        isSpriteLoopRunning = false
        mainHandler.removeCallbacks(spriteRunnable)
        mainHandler.removeCallbacks(frameRunnable)
    }

    private fun isNotificationAccessGranted(): Boolean {
        return NotificationManagerCompat
            .getEnabledListenerPackages(this)
            .contains(packageName)
    }

    private fun syncNotificationAccessAndSession() {
        if (!isNotificationAccessGranted()) {
            detachActiveController()
            albumArtView.visibility = View.GONE
            permissionButton.visibility = View.VISIBLE
            songTitleText.text = getString(R.string.permission_required_title)
            artistNameText.text = getString(R.string.permission_required_subtitle)
            setTransportControlsEnabled(false)
            updatePlaybackIcon(false)
            return
        }

        permissionButton.visibility = View.GONE
        albumArtView.visibility = View.VISIBLE
        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(
                activeSessionsChangedListener,
                listenerComponent,
                mainHandler
            )
            refreshActiveMediaSession()
        } catch (_: SecurityException) {
            albumArtView.visibility = View.GONE
            permissionButton.visibility = View.VISIBLE
            setTransportControlsEnabled(false)
        }
    }

    private fun detachSessionsListener() {
        try {
            mediaSessionManager.removeOnActiveSessionsChangedListener(activeSessionsChangedListener)
        } catch (_: Exception) {
            // Safe no-op if listener was not registered
        }
    }

    private fun refreshActiveMediaSession() {
        if (!isNotificationAccessGranted()) return
        try {
            val controllers = mediaSessionManager.getActiveSessions(listenerComponent)
            selectPreferredController(controllers)
        } catch (_: SecurityException) {
            albumArtView.visibility = View.GONE
            permissionButton.visibility = View.VISIBLE
            setTransportControlsEnabled(false)
        }
    }

    private fun selectPreferredController(controllers: List<MediaController>?) {
        val preferred = controllers?.firstOrNull { it.packageName == ANGHAMI_PACKAGE }
            ?: controllers?.firstOrNull()

        if (preferred?.sessionToken == activeController?.sessionToken && preferred != null) {
            updateTrackMetadata(preferred.metadata)
            updatePlaybackState(preferred.playbackState)
            return
        }

        detachActiveController()

        if (preferred == null) {
            showAlbumArtPlaceholder()
            songTitleText.text = getString(R.string.no_active_media_title)
            artistNameText.text = getString(R.string.no_active_media_subtitle)
            setTransportControlsEnabled(false)
            updatePlaybackIcon(false)
            return
        }

        activeController = preferred
        preferred.registerCallback(controllerCallback, mainHandler)
        setTransportControlsEnabled(true)
        updateTrackMetadata(preferred.metadata)
        updatePlaybackState(preferred.playbackState)
    }

    private fun detachActiveController() {
        activeController?.let { controller ->
            try {
                controller.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
                // Ignore if already unregistered
            }
        }
        activeController = null
    }

    private fun updateTrackMetadata(metadata: MediaMetadata?) {
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.description?.title?.toString()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.description?.subtitle?.toString()

        songTitleText.text = if (!title.isNullOrBlank()) {
            title
        } else {
            getString(R.string.unknown_track)
        }

        artistNameText.text = if (!artist.isNullOrBlank()) {
            artist
        } else {
            getString(R.string.unknown_artist)
        }

        updateAlbumArt(metadata)
    }

    private fun updateAlbumArt(metadata: MediaMetadata?) {
        currentArtRequestId += 1
        val requestId = currentArtRequestId

        val directBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: metadata?.description?.iconBitmap

        if (directBitmap != null) {
            showAlbumArtBitmap(directBitmap)
            return
        }

        val uriString = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata?.description?.iconUri?.toString()

        if (uriString.isNullOrBlank()) {
            showAlbumArtPlaceholder()
            return
        }

        val uri = Uri.parse(uriString)
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "content" && scheme != "file" && scheme != "android.resource") {
            showAlbumArtPlaceholder()
            return
        }

        artExecutor.execute {
            val decoded = try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } catch (_: Exception) {
                null
            }
            mainHandler.post {
                if (requestId == currentArtRequestId && !isDestroyed) {
                    if (decoded != null) {
                        showAlbumArtBitmap(decoded)
                    } else {
                        showAlbumArtPlaceholder()
                    }
                }
            }
        }
    }

    private fun showAlbumArtBitmap(bitmap: Bitmap) {
        albumArtView.setPadding(0, 0, 0, 0)
        albumArtView.scaleType = ImageView.ScaleType.CENTER_CROP
        albumArtView.setImageBitmap(bitmap)
    }

    private fun showAlbumArtPlaceholder() {
        val padPx = (20 * resources.displayMetrics.density).toInt()
        albumArtView.setPadding(padPx, padPx, padPx, padPx)
        albumArtView.scaleType = ImageView.ScaleType.CENTER_INSIDE
        albumArtView.setImageResource(R.drawable.ic_album_placeholder)
    }

    private fun updatePlaybackState(state: PlaybackState?) {
        val playbackState = state?.state ?: PlaybackState.STATE_NONE
        val playing = playbackState == PlaybackState.STATE_PLAYING ||
            playbackState == PlaybackState.STATE_BUFFERING
        updatePlaybackIcon(playing)
    }

    private fun updatePlaybackIcon(playing: Boolean) {
        isCurrentlyPlaying = playing
        if (playing) {
            playPauseButton.setImageResource(R.drawable.ic_pause)
            playPauseButton.contentDescription = getString(R.string.cd_pause)
        } else {
            playPauseButton.setImageResource(R.drawable.ic_play)
            playPauseButton.contentDescription = getString(R.string.cd_play)
        }
    }

    private fun setTransportControlsEnabled(enabled: Boolean) {
        val alpha = if (enabled) 1.0f else 0.4f
        previousButton.isEnabled = enabled
        playPauseButton.isEnabled = enabled
        nextButton.isEnabled = enabled
        previousButton.alpha = alpha
        playPauseButton.alpha = alpha
        nextButton.alpha = alpha
    }
}
