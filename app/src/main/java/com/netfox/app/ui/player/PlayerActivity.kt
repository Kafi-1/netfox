package com.netfox.app.ui.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Rational
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GestureDetectorCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.TimeBar
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.netfox.app.R
import com.netfox.app.data.local.WatchHistoryManager
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.model.Content
import com.netfox.app.databinding.ActivityPlayerBinding
import com.netfox.app.util.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs

@AndroidEntryPoint
class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var content: Content? = null
    private var showAd: Boolean = false
    private var maxQuality: String = Constants.QUALITY_720P
    private var isControlsLocked = false
    private var currentSpeed = 1.0f
    private val progressHandler = Handler(Looper.getMainLooper())
    private var isSeeking = false
    private var resumePositionMs: Long = 0L
    private var controlsVisible = true
    private val autoHideHandler = Handler(Looper.getMainLooper())
    private val autoHideDelay = 4000L

    private var swipeStartX = 0f
    private var swipeStartY = 0f
    private var swipeStartPosition = 0L
    private var isSwipingVertical = false
    private var isSwipingHorizontal = false
    private var isSwipingBrightness = false
    private var isSwipingVolume = false
    private var startBrightness = 0f
    private var startVolume = 0
    private lateinit var audioManager: AudioManager
    private var maxVolume = 0

    private var isLongPressing = false
    private var speedBeforeLongPress = 1.0f

    private var currentAspectRatioIndex = 0
    private val aspectRatioModes = arrayOf("Fit", "Fill", "16:9", "4:3")

    private var subtitlesEnabled = true
    private var wasPlayingBeforePause = false
    private var isActivityDestroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUI()
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

        content = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("content", Content::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("content")
        }
        showAd = intent.getBooleanExtra("show_ad", false)
        maxQuality = intent.getStringExtra("max_quality") ?: Constants.QUALITY_720P

        currentSpeed = PrefsManager.getPlaybackSpeed(this)
        subtitlesEnabled = PrefsManager.getSubtitlesEnabled(this)
        currentAspectRatioIndex = PrefsManager.getAspectIndex(this)
            .coerceIn(0, aspectRatioModes.size - 1)

        content?.let { c ->
            val entry = WatchHistoryManager.getContinueWatching(this).find { it.contentId == c.id }
            if (entry != null) {
                resumePositionMs = entry.positionMs
            }
        }

        binding.tvQualityBadge.text = maxQuality
        binding.tvTitle.text = content?.title ?: ""
        binding.btnSpeed.text = speedLabel(currentSpeed)
        applyAspectRatio()
        if (!subtitlesEnabled) binding.btnSubtitle.alpha = 0.4f

        setupGestures()
        setupControls()
        setupTimeBar()

        if (showAd) {
            showDemoAd()
        } else {
            startPlayback()
        }
    }

    private fun hideSystemUI() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    // ── Animations ──

    private fun showControls() {
        if (controlsVisible) return
        controlsVisible = true

        binding.topBar.apply {
            visibility = View.VISIBLE
            alpha = 0f
            translationY = -40f
            animate().alpha(1f).translationY(0f).setDuration(250)
                .setInterpolator(AccelerateDecelerateInterpolator()).start()
        }

        binding.controlsPanel.apply {
            visibility = View.VISIBLE
            alpha = 0f
            scaleX = 0.8f
            scaleY = 0.8f
            animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200)
                .setInterpolator(OvershootInterpolator(1.2f)).start()
        }

        binding.bottomPanel.apply {
            visibility = View.VISIBLE
            alpha = 0f
            translationY = 40f
            animate().alpha(1f).translationY(0f).setDuration(250)
                .setInterpolator(AccelerateDecelerateInterpolator()).start()
        }

        binding.bottomControls.visibility = View.VISIBLE
        scheduleAutoHide()
    }

    private fun hideControls() {
        if (!controlsVisible) return
        controlsVisible = false
        cancelAutoHide()

        binding.topBar.animate().alpha(0f).translationY(-40f).setDuration(200)
            .withEndAction { binding.topBar.visibility = View.GONE }.start()

        binding.controlsPanel.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(200)
            .withEndAction { binding.controlsPanel.visibility = View.GONE }.start()

        binding.bottomPanel.animate().alpha(0f).translationY(40f).setDuration(200)
            .withEndAction { binding.bottomPanel.visibility = View.GONE }.start()

        binding.bottomControls.animate().alpha(0f).setDuration(200)
            .withEndAction { binding.bottomControls.visibility = View.GONE }.start()
    }

    private fun toggleControls() {
        if (controlsVisible) hideControls() else showControls()
    }

    private fun scheduleAutoHide() {
        cancelAutoHide()
        autoHideHandler.postDelayed(autoHideRunnable, autoHideDelay)
    }

    private fun cancelAutoHide() {
        autoHideHandler.removeCallbacks(autoHideRunnable)
    }

    private val autoHideRunnable = Runnable {
        if (player?.isPlaying == true && !isSeeking) {
            hideControls()
        }
    }

    private fun animatePlayPause(isPlaying: Boolean) {
        binding.btnPlayPause.apply {
            animate().scaleX(0f).scaleY(0f).setDuration(100)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .withEndAction {
                    setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                    animate().scaleX(1f).scaleY(1f).setDuration(150)
                        .setInterpolator(OvershootInterpolator(2f)).start()
                }.start()
        }
    }

    // ── Gestures ──

    private fun setupGestures() {
        val gestureDetector = GestureDetectorCompat(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isControlsLocked) return false
                val screenWidth = binding.playerView.width
                val x = e.x

                if (x < screenWidth / 2) {
                    seekBy(-10000)
                    showSideSeek(true)
                } else {
                    seekBy(10000)
                    showSideSeek(false)
                }
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isControlsLocked) {
                    flashLockButton()
                    return true
                }
                toggleControls()
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (isControlsLocked) return
                isLongPressing = true
                speedBeforeLongPress = currentSpeed
                player?.playbackParameters = PlaybackParameters(2.0f)
                binding.tvSpeedIndicator.apply {
                    visibility = View.VISIBLE
                    alpha = 0f
                    scaleX = 0.5f
                    scaleY = 0.5f
                    animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200)
                        .setInterpolator(OvershootInterpolator()).start()
                }
            }
        })

        binding.gestureOverlay.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    swipeStartX = event.x
                    swipeStartY = event.y
                    swipeStartPosition = player?.currentPosition ?: 0
                    isSwipingVertical = false
                    isSwipingHorizontal = false
                    isSwipingBrightness = false
                    isSwipingVolume = false

                    val lp = window.attributes
                    startBrightness = if (lp.screenBrightness < 0) {
                        try {
                            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
                        } catch (_: Exception) { 0.5f }
                    } else lp.screenBrightness
                    startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                }

                MotionEvent.ACTION_MOVE -> {
                    if (isControlsLocked) return@setOnTouchListener true
                    val dx = event.x - swipeStartX
                    val dy = event.y - swipeStartY
                    val screenWidth = binding.playerView.width
                    val screenHeight = binding.playerView.height

                    if (!isSwipingVertical && !isSwipingHorizontal) {
                        if (abs(dx) > 50 && abs(dx) > abs(dy) * 1.5f) {
                            isSwipingHorizontal = true
                        } else if (abs(dy) > 50 && abs(dy) > abs(dx) * 1.5f) {
                            isSwipingVertical = true
                            isSwipingBrightness = swipeStartX < screenWidth / 2
                            isSwipingVolume = swipeStartX >= screenWidth / 2
                        }
                    }

                    if (isSwipingHorizontal) {
                        val seekDelta = (dx / screenWidth * 120000).toLong()
                        val duration = player?.duration ?: 0
                        if (duration > 0) {
                            val newPos = (swipeStartPosition + seekDelta).coerceIn(0, duration)
                            val diff = (newPos - swipeStartPosition) / 1000
                            val sign = if (diff >= 0) "+" else ""
                            binding.tvSeekIndicator.text = "${formatTime(newPos)} [${sign}${diff}s]"
                            binding.tvSeekIndicator.visibility = View.VISIBLE
                            binding.tvSeekIndicator.alpha = 1f
                        }
                    }

                    if (isSwipingBrightness) {
                        val delta = -(dy / screenHeight)
                        val newBrightness = (startBrightness + delta).coerceIn(0.01f, 1f)
                        val lp = window.attributes
                        lp.screenBrightness = newBrightness
                        window.attributes = lp
                        val percent = (newBrightness * 100).toInt()
                        showBrightnessIndicator(percent)
                    }

                    if (isSwipingVolume) {
                        val delta = -(dy / screenHeight) * maxVolume
                        val newVol = (startVolume + delta).toInt().coerceIn(0, maxVolume)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                        val percent = (newVol * 100) / maxVolume
                        showVolumeIndicator(percent)
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isLongPressing) {
                        isLongPressing = false
                        player?.playbackParameters = PlaybackParameters(speedBeforeLongPress)
                        binding.tvSpeedIndicator.animate().alpha(0f).scaleX(0.5f).scaleY(0.5f)
                            .setDuration(200).withEndAction {
                                binding.tvSpeedIndicator.visibility = View.GONE
                            }.start()
                    }

                    if (isSwipingHorizontal) {
                        val dx = event.x - swipeStartX
                        val screenWidth = binding.playerView.width
                        val seekDelta = (dx / screenWidth * 120000).toLong()
                        val duration = player?.duration ?: 0
                        if (duration > 0 && screenWidth > 0) {
                            val newPos = (swipeStartPosition + seekDelta).coerceIn(0, duration)
                            player?.seekTo(newPos)
                        }
                        hideSeekIndicator()
                    }

                    if (isSwipingBrightness || isSwipingVolume) {
                        hideSwipeIndicators()
                    }

                    isSwipingVertical = false
                    isSwipingHorizontal = false
                    isSwipingBrightness = false
                    isSwipingVolume = false
                }
            }
            true
        }
    }

    // ── Controls Setup ──

    private fun setupControls() {
        binding.btnPlayPause.setOnClickListener {
            if (isControlsLocked) return@setOnClickListener
            player?.let {
                if (it.isPlaying) it.pause() else it.play()
            }
            scheduleAutoHide()
        }

        binding.btnRewind.setOnClickListener {
            if (!isControlsLocked) {
                seekBy(-10000)
                showSeekIndicator("⟪ 10s")
                animateSeekButton(binding.btnRewind)
                scheduleAutoHide()
            }
        }

        binding.btnForward.setOnClickListener {
            if (!isControlsLocked) {
                seekBy(10000)
                showSeekIndicator("10s ⟫")
                animateSeekButton(binding.btnForward)
                scheduleAutoHide()
            }
        }

        binding.btnSpeed.setOnClickListener {
            if (!isControlsLocked) showSpeedSheet()
        }

        binding.btnSubtitle.setOnClickListener {
            if (!isControlsLocked) showSubtitleSheet()
        }

        binding.btnLock.setOnClickListener { lockControls() }
        binding.btnLockOverlay.setOnClickListener { unlockControls() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            binding.btnPip.setOnClickListener { enterPiPMode() }
        } else {
            binding.btnPip.visibility = View.GONE
        }

        binding.btnBack.setOnClickListener { finish() }

        binding.btnRotate.setOnClickListener {
            requestedOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }

        binding.btnAspectRatio.setOnClickListener {
            if (!isControlsLocked) cycleAspectRatio()
        }

        binding.btnAudioTrack.setOnClickListener {
            if (!isControlsLocked) showAudioTrackSheet()
        }

        binding.btnQuality.setOnClickListener {
            if (!isControlsLocked) showQualitySheet()
        }

        binding.btnSkipIntro.setOnClickListener {
            if (!isControlsLocked) {
                seekBy(30000)
                showSeekIndicator("+30s Skip")
                binding.btnSkipIntro.animate().alpha(0f).setDuration(300).withEndAction {
                    binding.btnSkipIntro.visibility = View.GONE
                    binding.btnSkipIntro.alpha = 1f
                }.start()
            }
        }
    }

    private fun lockControls() {
        isControlsLocked = true
        hideControls()
        binding.btnLockOverlay.apply {
            visibility = View.VISIBLE
            alpha = 0f
            animate().alpha(1f).setDuration(300).start()
        }
        autoHideHandler.postDelayed({
            binding.btnLockOverlay.animate().alpha(0f).setDuration(500).start()
        }, 2000)
    }

    private fun unlockControls() {
        isControlsLocked = false
        binding.btnLockOverlay.animate().alpha(0f).setDuration(200).withEndAction {
            binding.btnLockOverlay.visibility = View.GONE
        }.start()
        showControls()
    }

    private fun flashLockButton() {
        binding.btnLockOverlay.apply {
            visibility = View.VISIBLE
            alpha = 1f
            animate().alpha(0f).setDuration(1500).setStartDelay(1000).start()
        }
    }

    private fun animateSeekButton(view: View) {
        view.animate().scaleX(0.7f).scaleY(0.7f).setDuration(100).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(150)
                .setInterpolator(OvershootInterpolator(2f)).start()
        }.start()
    }

    private fun cycleAspectRatio() {
        currentAspectRatioIndex = (currentAspectRatioIndex + 1) % aspectRatioModes.size
        applyAspectRatio()
        PrefsManager.saveAspectIndex(this, currentAspectRatioIndex)
        showSeekIndicator("Aspect: ${aspectRatioModes[currentAspectRatioIndex]}")
        scheduleAutoHide()
    }

    private fun applyAspectRatio() {
        val mode = aspectRatioModes[currentAspectRatioIndex]
        when (mode) {
            "Fit" -> binding.playerView.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            "Fill" -> binding.playerView.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
            "16:9" -> binding.playerView.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
            "4:3" -> binding.playerView.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
        }
        binding.btnAspectRatio.text = mode
    }

    private fun speedLabel(speed: Float): String {
        if (speed == 1.0f) return "1x"
        return if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"
    }

    // ── TimeBar ──

    private fun setupTimeBar() {
        binding.timeBar.addListener(object : TimeBar.OnScrubListener {
            override fun onScrubStart(timeBar: TimeBar, position: Long) {
                isSeeking = true
                cancelAutoHide()
            }

            override fun onScrubMove(timeBar: TimeBar, position: Long) {
                binding.tvCurrentTime.text = formatTime(position)
            }

            override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                isSeeking = false
                if (!canceled) {
                    player?.seekTo(position)
                }
                scheduleAutoHide()
            }
        })
    }

    // ── Progress ──

    private val progressRunnable = object : Runnable {
        override fun run() {
            if (isActivityDestroyed) return
            player?.let { p ->
                if (p.duration > 0) {
                    val position = p.currentPosition
                    val duration = p.duration
                    val buffered = p.bufferedPosition

                    if (!isSeeking) {
                        binding.timeBar.setPosition(position)
                        binding.tvCurrentTime.text = formatTime(position)
                    }
                    binding.timeBar.setDuration(duration)
                    binding.timeBar.setBufferedPosition(buffered)
                    binding.tvDuration.text = formatTime(duration)

                    if (position in 1000..60000) {
                        if (binding.btnSkipIntro.visibility != View.VISIBLE) {
                            binding.btnSkipIntro.apply {
                                visibility = View.VISIBLE
                                alpha = 0f
                                animate().alpha(1f).setDuration(300).start()
                            }
                        }
                    } else {
                        if (binding.btnSkipIntro.visibility == View.VISIBLE) {
                            binding.btnSkipIntro.animate().alpha(0f).setDuration(200).withEndAction {
                                binding.btnSkipIntro.visibility = View.GONE
                            }.start()
                        }
                    }
                }
            }
            progressHandler.postDelayed(this, 200)
        }
    }

    private fun startProgressUpdate() {
        progressHandler.post(progressRunnable)
    }

    private fun stopProgressUpdate() {
        progressHandler.removeCallbacks(progressRunnable)
    }

    private fun formatTime(ms: Long): String {
        val totalSec = ms / 1000
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, seconds)
        else String.format("%d:%02d", minutes, seconds)
    }

    private fun seekBy(millis: Long) {
        player?.let {
            val duration = it.duration
            if (duration <= 0) return
            val newPos = (it.currentPosition + millis).coerceIn(0, duration)
            it.seekTo(newPos)
        }
    }

    private fun showSeekIndicator(text: String) {
        binding.tvSeekIndicator.text = text
        binding.tvSeekIndicator.visibility = View.VISIBLE
        binding.tvSeekIndicator.animate().cancel()
        binding.tvSeekIndicator.animate()
            .alpha(1f).setDuration(150).withEndAction {
                binding.tvSeekIndicator.animate()
                    .alpha(0f).setDuration(400).setStartDelay(600).withEndAction {
                        binding.tvSeekIndicator.visibility = View.GONE
                    }.start()
            }.start()
    }

    private fun hideSeekIndicator() {
        binding.tvSeekIndicator.animate().cancel()
        binding.tvSeekIndicator.animate().alpha(0f).setDuration(250).withEndAction {
            binding.tvSeekIndicator.visibility = View.GONE
        }.start()
    }

    // ── MovieBox-style side / edge indicators ──

    private fun showSideSeek(isLeft: Boolean) {
        val overlay = if (isLeft) binding.leftSeekOverlay else binding.rightSeekOverlay
        overlay.animate().cancel()
        overlay.visibility = View.VISIBLE
        overlay.alpha = 1f
        overlay.animate().alpha(0f).setStartDelay(550).setDuration(300)
            .withEndAction { overlay.visibility = View.GONE }.start()
    }

    private fun showBrightnessIndicator(percent: Int) {
        binding.brightnessPanel.apply { animate().cancel(); alpha = 1f; visibility = View.VISIBLE }
        binding.tvBrightnessPercent.text = "$percent%"
        setLevel(binding.brightnessFill, percent)
    }

    private fun showVolumeIndicator(percent: Int) {
        binding.volumePanel.apply { animate().cancel(); alpha = 1f; visibility = View.VISIBLE }
        binding.tvVolumePercent.text = "$percent%"
        setLevel(binding.volumeFill, percent)
    }

    private fun setLevel(fill: View, percent: Int) {
        val h = (dp(120) * percent.coerceIn(0, 100) / 100f).toInt().coerceAtLeast(dp(2))
        fill.layoutParams = fill.layoutParams.apply { height = h }
        fill.requestLayout()
    }

    private fun hideSwipeIndicators() {
        hideIndicatorPanel(binding.brightnessPanel)
        hideIndicatorPanel(binding.volumePanel)
        hideSeekIndicator()
    }

    private fun hideIndicatorPanel(panel: View) {
        if (panel.visibility != View.VISIBLE) return
        panel.animate().cancel()
        panel.animate().alpha(0f).setDuration(200).withEndAction {
            panel.visibility = View.GONE
            panel.alpha = 1f
        }.start()
    }

    // ── Bottom Sheet Dialogs ──

    private fun showSpeedSheet() {
        val speeds = listOf(
            "0.25x" to 0.25f,
            "0.5x" to 0.5f,
            "0.75x" to 0.75f,
            "Normal" to 1.0f,
            "1.25x" to 1.25f,
            "1.5x" to 1.5f,
            "1.75x" to 1.75f,
            "2x" to 2.0f
        )

        showBottomSheet("Playback Speed", speeds.map { it.first }, speeds.indexOfFirst { it.second == currentSpeed }) { index ->
            currentSpeed = speeds[index].second
            player?.playbackParameters = PlaybackParameters(currentSpeed)
            binding.btnSpeed.text = speedLabel(currentSpeed)
            PrefsManager.savePlaybackSpeed(this, currentSpeed)
        }
    }

    private fun showAudioTrackSheet() {
        player?.let { exoPlayer ->
            val tracks = exoPlayer.currentTracks
            val audioTracks = mutableListOf<Triple<String, TrackSelectionOverride, Boolean>>()

            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_AUDIO) {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val lang = format.language?.uppercase() ?: ""
                        val label = format.label ?: lang.ifEmpty { "Track ${audioTracks.size + 1}" }
                        val displayName = if (lang.isNotEmpty() && label != lang) "$label ($lang)" else label
                        val override = TrackSelectionOverride(group.mediaTrackGroup, i)
                        val isSelected = group.isTrackSelected(i)
                        audioTracks.add(Triple(displayName, override, isSelected))
                    }
                }
            }

            if (audioTracks.isEmpty()) {
                Toast.makeText(this, "No audio tracks available", Toast.LENGTH_SHORT).show()
                return
            }

            val selectedIndex = audioTracks.indexOfFirst { it.third }
            showBottomSheet("Audio Track", audioTracks.map { it.first }, selectedIndex) { index ->
                val override = audioTracks[index].second
                trackSelector?.parameters = trackSelector!!.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .addOverride(override)
                    .build()
            }
        }
    }

    private fun showSubtitleSheet() {
        player?.let { exoPlayer ->
            val tracks = exoPlayer.currentTracks
            val subtitleTracks = mutableListOf<Pair<String, TrackSelectionOverride?>>()

            subtitleTracks.add(Pair("Off", null))

            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_TEXT) {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val lang = format.language?.uppercase() ?: ""
                        val label = format.label ?: lang.ifEmpty { "Subtitle ${subtitleTracks.size}" }
                        val displayName = if (lang.isNotEmpty() && label != lang) "$label ($lang)" else label
                        val override = TrackSelectionOverride(group.mediaTrackGroup, i)
                        subtitleTracks.add(Pair(displayName, override))
                    }
                }
            }

            if (subtitleTracks.size <= 1) {
                Toast.makeText(this, "No subtitles available", Toast.LENGTH_SHORT).show()
                return
            }

            val selectedIndex = if (!subtitlesEnabled) 0 else {
                var found = 0
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSelected(i)) {
                                found = subtitleTracks.indexOfFirst { it.second != null &&
                                    it.second!!.mediaTrackGroup == group.mediaTrackGroup }
                                if (found < 0) found = 0
                            }
                        }
                    }
                }
                found
            }

            showBottomSheet("Subtitles", subtitleTracks.map { it.first }, selectedIndex) { index ->
                if (index == 0) {
                    subtitlesEnabled = false
                    trackSelector?.parameters = trackSelector!!.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    binding.btnSubtitle.alpha = 0.4f
                } else {
                    subtitlesEnabled = true
                    val override = subtitleTracks[index].second!!
                    trackSelector?.parameters = trackSelector!!.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .addOverride(override)
                        .build()
                    binding.btnSubtitle.alpha = 1.0f
                }
                PrefsManager.saveSubtitlesEnabled(this, subtitlesEnabled)
            }
        }
    }

    private fun showQualitySheet() {
        player?.let { exoPlayer ->
            val tracks = exoPlayer.currentTracks
            val videoTracks = mutableListOf<Triple<String, TrackSelectionOverride?, Boolean>>()

            videoTracks.add(Triple("Auto", null, false))
            var hasManualOverride = false

            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val height = format.height
                        val label = when {
                            height >= 2160 -> "4K (${height}p)"
                            height >= 1080 -> "Full HD (${height}p)"
                            height >= 720 -> "HD (${height}p)"
                            height >= 480 -> "SD (${height}p)"
                            height > 0 -> "${height}p"
                            else -> "Quality ${videoTracks.size}"
                        }
                        val override = TrackSelectionOverride(group.mediaTrackGroup, i)
                        val isSelected = group.isTrackSelected(i)
                        videoTracks.add(Triple(label, override, isSelected))
                    }
                }
            }

            val currentParams = trackSelector?.parameters
            val hasVideoOverrides = currentParams?.overrides?.any { (_, override) ->
                override.type == C.TRACK_TYPE_VIDEO
            } ?: false
            if (!hasVideoOverrides) {
                hasManualOverride = false
            } else {
                hasManualOverride = true
            }

            val selectedIndex = if (!hasManualOverride) 0 else {
                videoTracks.indexOfFirst { it.third }.takeIf { it > 0 } ?: 0
            }

            if (videoTracks.size <= 1) {
                Toast.makeText(this, "No quality options available", Toast.LENGTH_SHORT).show()
                return
            }

            showBottomSheet("Quality", videoTracks.map { it.first }, selectedIndex) { index ->
                if (index == 0) {
                    trackSelector?.parameters = trackSelector!!.buildUponParameters()
                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .setMaxVideoSize(getMaxWidth(), getMaxHeight())
                        .build()
                } else {
                    val override = videoTracks[index].second!!
                    trackSelector?.parameters = trackSelector!!.buildUponParameters()
                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .addOverride(override)
                        .build()
                }
            }
        }
    }

    private fun showBottomSheet(title: String, items: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
        val dialog = BottomSheetDialog(this, R.style.PlayerBottomSheet)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_bottom_sheet)
            setPadding(0, dp(12), 0, dp(24))
        }

        val handle = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(4)
                bottomMargin = dp(16)
            }
            setBackgroundColor(Color.parseColor("#66FFFFFF"))
        }
        container.addView(handle)

        val titleView = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(24), dp(4), dp(24), dp(16))
        }
        container.addView(titleView)

        items.forEachIndexed { index, item ->
            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(24), dp(14), dp(24), dp(14))
                isClickable = true
                isFocusable = true
                setBackgroundResource(R.drawable.bg_sheet_item)
                isSelected = index == selectedIndex

                setOnClickListener {
                    onSelect(index)
                    dialog.dismiss()
                }
            }

            val label = TextView(this).apply {
                text = item
                setTextColor(if (index == selectedIndex) Color.parseColor("#E50914") else Color.WHITE)
                textSize = 15f
                if (index == selectedIndex) typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            itemLayout.addView(label)

            if (index == selectedIndex) {
                val check = ImageView(this).apply {
                    setImageResource(R.drawable.ic_check)
                    setColorFilter(Color.parseColor("#E50914"))
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                }
                itemLayout.addView(check)
            }

            container.addView(itemLayout)
        }

        dialog.setContentView(container)
        dialog.window?.apply {
            navigationBarColor = Color.parseColor("#141414")
            findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.setBackgroundColor(Color.TRANSPARENT)
        }
        dialog.show()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
    }

    // ── PiP ──

    private fun enterPiPMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onPictureInPictureModeChanged(isInPiPMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPiPMode, newConfig)
        if (isInPiPMode) {
            hideControls()
            binding.gestureOverlay.visibility = View.GONE
            binding.btnLockOverlay.visibility = View.GONE
        } else {
            binding.gestureOverlay.visibility = View.VISIBLE
        }
    }

    // ── Ad ──

    private fun showDemoAd() {
        binding.adOverlay.visibility = View.VISIBLE
        binding.playerView.visibility = View.GONE
        binding.gestureOverlay.visibility = View.GONE

        object : CountDownTimer(5000, 1000) {
            override fun onTick(millisRemaining: Long) {
                val seconds = (millisRemaining / 1000).toInt() + 1
                binding.tvAdSkip.text = getString(R.string.ad_skip, seconds)
            }

            override fun onFinish() {
                binding.adOverlay.visibility = View.GONE
                binding.playerView.visibility = View.VISIBLE
                binding.gestureOverlay.visibility = View.VISIBLE
                startPlayback()
            }
        }.start()
    }

    // ── Playback ──

    private fun startPlayback() {
        val streamUrl = content?.streamUrl
        if (streamUrl.isNullOrEmpty()) { finish(); return }

        try {
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(15000, 50000, 1500, 3000)
                .build()

            trackSelector = DefaultTrackSelector(this).apply {
                setParameters(buildUponParameters()
                    .setMaxVideoSize(getMaxWidth(), getMaxHeight())
                    .setPreferredTextLanguage("en")
                )
            }

            val httpClient = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            val dataSourceFactory = OkHttpDataSource.Factory(httpClient)
                .setUserAgent("Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")

            val requestHeaders = HashMap<String, String>()
            val headersJson = content?.headersJson
            if (!headersJson.isNullOrBlank()) {
                try {
                    val obj = JSONObject(headersJson)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k.equals("User-Agent", ignoreCase = true)) continue
                        val v = obj.optString(k, "")
                        if (v.isNotBlank()) requestHeaders[k] = v
                    }
                } catch (_: Exception) {
                }
            }
            val referer = content?.referer
            if (!referer.isNullOrEmpty() && !requestHeaders.containsKey("Referer")) {
                requestHeaders["Referer"] = referer
            }
            if (requestHeaders.isNotEmpty()) {
                dataSourceFactory.setDefaultRequestProperties(requestHeaders)
            }

            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

            player = ExoPlayer.Builder(this)
                .setLoadControl(loadControl)
                .setTrackSelector(trackSelector!!)
                .setMediaSourceFactory(mediaSourceFactory)
                .build().apply {
                binding.playerView.player = this
                binding.playerView.useController = false

                val mediaItem = buildMediaItem(streamUrl)
                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true
                playbackParameters = PlaybackParameters(currentSpeed)

                if (!subtitlesEnabled) {
                    this@PlayerActivity.trackSelector?.let { ts ->
                        ts.parameters = ts.buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                    }
                }

                if (resumePositionMs > 0) {
                    seekTo(resumePositionMs)
                }

                startProgressUpdate()

                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        binding.bufferingIndicator.visibility = View.GONE
                        binding.tvPlayerError.visibility = View.VISIBLE
                        val errorMsg = when (error.errorCode) {
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
                                "Network error. Check your connection."
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                                "Connection timed out. Tap to retry."
                            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                                "Unsupported format."
                            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                                "Server error. Content may be unavailable."
                            else -> "Playback error. Tap to retry."
                        }
                        binding.tvPlayerError.text = errorMsg
                        binding.tvPlayerError.setOnClickListener {
                            binding.tvPlayerError.visibility = View.GONE
                            player?.prepare()
                            player?.play()
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        animatePlayPause(isPlaying)
                        if (isPlaying && controlsVisible) {
                            scheduleAutoHide()
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                binding.bufferingIndicator.visibility = View.VISIBLE
                                binding.btnPlayPause.alpha = 0.5f
                            }
                            Player.STATE_READY -> {
                                binding.bufferingIndicator.visibility = View.GONE
                                binding.btnPlayPause.alpha = 1f
                            }
                            Player.STATE_ENDED -> {
                                binding.bufferingIndicator.visibility = View.GONE
                                showControls()
                                cancelAutoHide()
                            }
                            Player.STATE_IDLE -> {
                                binding.bufferingIndicator.visibility = View.GONE
                            }
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        var hasSubtitle = false
                        var audioTrackCount = 0
                        for (group in tracks.groups) {
                            if (group.type == C.TRACK_TYPE_TEXT) hasSubtitle = true
                            if (group.type == C.TRACK_TYPE_AUDIO) {
                                audioTrackCount += group.length
                            }
                        }
                        binding.btnSubtitle.visibility = if (hasSubtitle) View.VISIBLE else View.GONE
                        binding.btnAudioTrack.visibility = if (audioTrackCount > 1) View.VISIBLE else View.GONE
                    }
                })
            }
        } catch (e: Exception) {
            binding.tvPlayerError.visibility = View.VISIBLE
            binding.tvPlayerError.text = "Failed to start playback. Tap to retry."
            binding.tvPlayerError.setOnClickListener {
                binding.tvPlayerError.visibility = View.GONE
                startPlayback()
            }
        }
    }

    private fun buildMediaItem(url: String): MediaItem {
        val builder = MediaItem.Builder().setUri(url)

        when {
            url.contains(".m3u8", ignoreCase = true) -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            url.contains(".mpd", ignoreCase = true) -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
            url.contains("rtsp://", ignoreCase = true) -> builder.setMimeType(MimeTypes.APPLICATION_RTSP)
            url.contains(".mkv", ignoreCase = true) -> builder.setMimeType(MimeTypes.VIDEO_MATROSKA)
            url.contains(".mp4", ignoreCase = true) -> builder.setMimeType(MimeTypes.VIDEO_MP4)
            url.contains(".avi", ignoreCase = true) -> builder.setMimeType("video/x-msvideo")
        }

        content?.subtitleUrl?.let { subUrl ->
            if (subUrl.isNotEmpty()) {
                val subtitle = MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(subUrl))
                    .setMimeType(if (subUrl.endsWith(".vtt")) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP)
                    .setLanguage("en")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                builder.setSubtitleConfigurations(listOf(subtitle))
            }
        }

        return builder.build()
    }

    private fun getMaxWidth(): Int {
        return when (maxQuality) {
            Constants.QUALITY_360P -> 640
            Constants.QUALITY_480P -> 854
            Constants.QUALITY_720P -> 1280
            Constants.QUALITY_1080P -> 1920
            Constants.QUALITY_4K -> 3840
            else -> 1280
        }
    }

    private fun getMaxHeight(): Int {
        return when (maxQuality) {
            Constants.QUALITY_360P -> 360
            Constants.QUALITY_480P -> 480
            Constants.QUALITY_720P -> 720
            Constants.QUALITY_1080P -> 1080
            Constants.QUALITY_4K -> 2160
            else -> 720
        }
    }

    private fun saveWatchProgress() {
        val c = content ?: return
        val p = player ?: return
        if (p.duration <= 0) return
        WatchHistoryManager.saveProgress(
            context = this,
            contentId = c.id,
            title = c.title,
            posterUrl = c.posterUrl,
            streamUrl = c.streamUrl,
            category = c.category,
            positionMs = p.currentPosition,
            durationMs = p.duration
        )
    }

    override fun onPause() {
        super.onPause()
        val inPiP = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
        if (!inPiP) {
            wasPlayingBeforePause = player?.isPlaying == true
            stopProgressUpdate()
            cancelAutoHide()
            saveWatchProgress()
            player?.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        if (wasPlayingBeforePause && player != null) {
            player?.play()
            startProgressUpdate()
        }
    }

    override fun onStop() {
        super.onStop()
        val inPiP = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
        if (inPiP) {
            stopProgressUpdate()
            cancelAutoHide()
            saveWatchProgress()
            player?.pause()
        }
    }

    override fun onDestroy() {
        isActivityDestroyed = true
        stopProgressUpdate()
        cancelAutoHide()
        saveWatchProgress()
        player?.release()
        player = null
        super.onDestroy()
    }
}
