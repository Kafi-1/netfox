package com.netfox.app.ui.player

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.util.Rational
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GestureDetectorCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.netfox.app.R
import com.netfox.app.data.local.WatchHistoryManager
import com.netfox.app.data.model.Content
import com.netfox.app.databinding.ActivityPlayerBinding
import com.netfox.app.util.Constants
import dagger.hilt.android.AndroidEntryPoint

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        content = intent.getParcelableExtra("content")
        showAd = intent.getBooleanExtra("show_ad", false)
        maxQuality = intent.getStringExtra("max_quality") ?: Constants.QUALITY_720P

        binding.tvQualityBadge.text = maxQuality
        binding.tvTitle.text = content?.title ?: ""

        setupGestures()
        setupControls()

        if (showAd) {
            showDemoAd()
        } else {
            startPlayback()
        }
    }

    private fun setupGestures() {
        val gestureDetector = GestureDetectorCompat(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isControlsLocked) return false
                val screenWidth = binding.playerView.width
                val x = e.x

                if (x < screenWidth / 2) {
                    // Left side - rewind 10s
                    seekBy(-10000)
                    showSeekIndicator("⟪ 10s")
                } else {
                    // Right side - forward 10s
                    seekBy(10000)
                    showSeekIndicator("10s ⟫")
                }
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isControlsLocked) return false
                toggleControls()
                return true
            }
        })

        binding.gestureOverlay.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }
    }

    private fun setupControls() {
        // Play/Pause
        binding.btnPlayPause.setOnClickListener {
            if (isControlsLocked) return@setOnClickListener
            player?.let {
                if (it.isPlaying) {
                    it.pause()
                    binding.btnPlayPause.text = "▶"
                } else {
                    it.play()
                    binding.btnPlayPause.text = "⏸"
                }
            }
        }

        // Rewind 10s
        binding.btnRewind.setOnClickListener {
            if (!isControlsLocked) seekBy(-10000)
        }

        // Forward 10s
        binding.btnForward.setOnClickListener {
            if (!isControlsLocked) seekBy(10000)
        }

        // Speed
        binding.btnSpeed.setOnClickListener {
            if (!isControlsLocked) showSpeedDialog()
        }

        // Subtitle
        binding.btnSubtitle.setOnClickListener {
            if (!isControlsLocked) toggleSubtitles()
        }

        // Lock
        binding.btnLock.setOnClickListener {
            isControlsLocked = !isControlsLocked
            binding.btnLock.text = if (isControlsLocked) "🔒" else "🔓"
            binding.controlsPanel.visibility = if (isControlsLocked) View.GONE else View.VISIBLE
            if (isControlsLocked) {
                Toast.makeText(this, "Controls locked", Toast.LENGTH_SHORT).show()
            }
        }

        // PiP - only show on Android 8+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            binding.btnPip.setOnClickListener { enterPiPMode() }
        } else {
            binding.btnPip.visibility = View.GONE
        }

        // Back
        binding.btnBack.setOnClickListener { finish() }

        // Rotate
        binding.btnRotate.setOnClickListener {
            requestedOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }
    }

    private fun seekBy(millis: Long) {
        player?.let {
            val newPos = (it.currentPosition + millis).coerceIn(0, it.duration)
            it.seekTo(newPos)
        }
    }

    private fun showSeekIndicator(text: String) {
        binding.tvSeekIndicator.text = text
        binding.tvSeekIndicator.visibility = View.VISIBLE
        binding.tvSeekIndicator.animate().alpha(1f).setDuration(200).withEndAction {
            binding.tvSeekIndicator.animate().alpha(0f).setDuration(500).setStartDelay(500).withEndAction {
                binding.tvSeekIndicator.visibility = View.GONE
            }
        }
    }

    private fun toggleControls() {
        val visible = binding.controlsPanel.visibility == View.VISIBLE
        binding.controlsPanel.visibility = if (visible) View.GONE else View.VISIBLE
        binding.topBar.visibility = if (visible) View.GONE else View.VISIBLE
    }

    private fun showSpeedDialog() {
        val speeds = arrayOf("0.5x", "0.75x", "1.0x (Normal)", "1.25x", "1.5x", "2.0x")
        val speedValues = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

        AlertDialog.Builder(this, R.style.Theme_NetFox)
            .setTitle("Playback Speed")
            .setItems(speeds) { _, which ->
                currentSpeed = speedValues[which]
                player?.playbackParameters = PlaybackParameters(currentSpeed)
                binding.btnSpeed.text = speeds[which].replace(" (Normal)", "")
            }
            .show()
    }

    private fun toggleSubtitles() {
        player?.let { exoPlayer ->
            val tracks = exoPlayer.currentTracks
            var hasTextTrack = false

            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_TEXT) {
                    hasTextTrack = true
                    val isSelected = group.isSelected
                    if (isSelected) {
                        // Disable subtitles
                        trackSelector?.parameters = trackSelector!!.buildUponParameters()
                            .setRendererDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        binding.btnSubtitle.alpha = 0.5f
                        Toast.makeText(this, "Subtitles OFF", Toast.LENGTH_SHORT).show()
                    } else {
                        // Enable subtitles
                        trackSelector?.parameters = trackSelector!!.buildUponParameters()
                            .setRendererDisabled(C.TRACK_TYPE_TEXT, false)
                            .build()
                        binding.btnSubtitle.alpha = 1.0f
                        Toast.makeText(this, "Subtitles ON", Toast.LENGTH_SHORT).show()
                    }
                    break
                }
            }

            if (!hasTextTrack) {
                Toast.makeText(this, "No subtitles available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun enterPiPMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        } else {
            Toast.makeText(this, "PiP not supported on this device", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPictureInPictureModeChanged(isInPiPMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPiPMode, newConfig)
        if (isInPiPMode) {
            binding.controlsPanel.visibility = View.GONE
            binding.topBar.visibility = View.GONE
            binding.gestureOverlay.visibility = View.GONE
        } else {
            binding.gestureOverlay.visibility = View.VISIBLE
        }
    }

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

    private fun startPlayback() {
        val streamUrl = content?.streamUrl ?: run { finish(); return }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15000, 50000, 2500, 5000)
            .build()

        trackSelector = DefaultTrackSelector(this).apply {
            setParameters(buildUponParameters()
                .setMaxVideoSize(getMaxWidth(), getMaxHeight())
                .setPreferredTextLanguage("en")
            )
        }

        player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector!!)
            .build().apply {
                binding.playerView.player = this
                binding.playerView.useController = false

                val mediaItem = buildMediaItem(streamUrl)
                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true

                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        binding.tvPlayerError.visibility = View.VISIBLE
                        binding.tvPlayerError.text = "Playback error: ${error.message}"
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        binding.btnPlayPause.text = if (isPlaying) "⏸" else "▶"
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        var hasSubtitle = false
                        for (group in tracks.groups) {
                            if (group.type == C.TRACK_TYPE_TEXT) {
                                hasSubtitle = true
                                break
                            }
                        }
                        binding.btnSubtitle.visibility = if (hasSubtitle) View.VISIBLE else View.GONE
                    }
                })
            }
    }

    private fun buildMediaItem(url: String): MediaItem {
        val builder = MediaItem.Builder().setUri(url)

        when {
            url.contains(".m3u8") -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            url.contains(".mpd") -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
            url.contains("rtsp://") -> builder.setMimeType(MimeTypes.APPLICATION_RTSP)
        }

        // Add subtitle if available from content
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
        saveWatchProgress()
        player?.pause()
    }

    override fun onResume() {
        super.onResume()
        player?.play()
    }

    override fun onDestroy() {
        super.onDestroy()
        saveWatchProgress()
        player?.release()
        player = null
    }
}
