package com.example.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.util.TypedValue
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.VideoEntity
import com.example.data.media.LocalMediaImporter
import com.example.data.model.AspectRatioMode
import com.example.data.model.PlaybackRequest
import com.example.data.model.ResumeBehavior
import com.example.data.model.SubtitleBgOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.UserPreferences
import com.example.data.repository.VideoRepository
import com.example.ui.components.VideoInfoDialog
import com.example.ui.theme.AmberCoral
import com.example.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

internal fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    allLibraryVideos: List<VideoEntity>,
    repository: VideoRepository,
    preferences: UserPreferences,
    isInPipMode: Boolean,
    onSubtitleSizePrefChange: (SubtitleSizeOption) -> Unit,
    onSubtitleBgPrefChange: (SubtitleBgOption) -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    val queueVideos = remember(request.videoUris, allLibraryVideos) {
        val map = allLibraryVideos.associateBy { it.uri }
        request.videoUris.map { uriStr ->
            map[uriStr] ?: VideoEntity(
                uri = uriStr,
                fileName = Uri.parse(uriStr).lastPathSegment?.substringAfterLast('/') ?: "Video",
                displayTitle = Uri.parse(uriStr).lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Video",
            )
        }
    }

    var currentIndex by remember(request) { mutableIntStateOf(request.startIndex.coerceIn(0, (queueVideos.size - 1).coerceAtLeast(0))) }
    val currentUri = queueVideos.getOrNull(currentIndex)?.uri.orEmpty()
    val observedVideo by remember(currentUri) { repository.observeVideoByUri(currentUri) }.collectAsState(initial = queueVideos.getOrNull(currentIndex))
    val currentVideo = observedVideo ?: queueVideos.getOrNull(currentIndex)
    val bookmarks by remember(currentUri) { repository.observeBookmarksForVideo(currentUri) }.collectAsState(initial = emptyList())

    // Player UI & feature states
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var isUserScrubbing by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(preferences.defaultSpeed) }
    var skipSilence by remember { mutableStateOf(false) }
    var rememberSpeedForVideo by remember { mutableStateOf(false) }
    var aspectRatioMode by remember { mutableStateOf(AspectRatioMode.FIT) }
    var boostGainMb by remember { mutableIntStateOf(0) }
    var sleepRemainingSec by remember { mutableStateOf<Int?>(null) }
    var sleepAtEndOfVideo by remember { mutableStateOf(false) }
    var abPointA by remember { mutableStateOf<Long?>(null) }
    var abPointB by remember { mutableStateOf<Long?>(null) }
    var showAbLoopBar by remember { mutableStateOf(false) }
    var resumePromptPosMs by remember { mutableStateOf<Long?>(null) }
    var autoNextCountdownSec by remember { mutableStateOf<Int?>(null) }
    var isLandscapeForced by remember { mutableStateOf(false) }
    var videoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }

    // Subtitle & tracks
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleSize by remember { mutableStateOf(preferences.subtitleSize) }
    var subtitleBg by remember { mutableStateOf(preferences.subtitleBg) }
    var subtitleDelayMs by remember { mutableLongStateOf(0L) }

    // Sheets / Dialogs
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var tracksSheetInitialTab by remember { mutableIntStateOf(0) }
    var showAudioBoostSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var queueSheetInitialTab by remember { mutableIntStateOf(0) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Gesture HUD state
    var hudState by remember { mutableStateOf(GestureHudState()) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var screenBrightness by remember { mutableFloatStateOf(0.5f) }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setSeekBackIncrementMs(preferences.doubleTapSeekSeconds * 1000L)
            .setSeekForwardIncrementMs(preferences.doubleTapSeekSeconds * 1000L)
            .build()
    }

    val mediaSession = remember(exoPlayer) {
        runCatching { MediaSession.Builder(context, exoPlayer).build() }.getOrNull()
    }

    var loudnessEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    fun rebuildTrackOptions(tracks: Tracks) {
        val audioOut = mutableListOf<TrackOption>()
        val subOut = mutableListOf<TrackOption>()
        var textDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (t in 0 until group.length) {
                        val fmt = group.getTrackFormat(t)
                        val lang = fmt.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() }
                        val title = fmt.label ?: lang ?: "Audio Track ${audioOut.size + 1}"
                        val sub = listOfNotNull(
                            if (fmt.channelCount > 0) "${fmt.channelCount}ch" else null,
                            fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US),
                        ).joinToString(" • ")
                        audioOut.add(
                            TrackOption(
                                id = "a_${groupIdx}_$t",
                                label = title,
                                subLabel = sub,
                                isSelected = group.isTrackSelected(t),
                                groupIndex = groupIdx,
                                trackIndex = t,
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (t in 0 until group.length) {
                        val fmt = group.getTrackFormat(t)
                        val lang = fmt.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() }
                        val title = fmt.label ?: lang ?: "Subtitle ${subOut.size + 1}"
                        val sub = fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US).orEmpty()
                        val selected = group.isTrackSelected(t)
                        if (selected) textDisabled = false
                        subOut.add(
                            TrackOption(
                                id = "s_${groupIdx}_$t",
                                label = title,
                                subLabel = sub,
                                isSelected = selected,
                                groupIndex = groupIdx,
                                trackIndex = t,
                            )
                        )
                    }
                }
            }
        }
        val finalSubs = buildList {
            add(TrackOption(id = "s_off", label = "Off", isSelected = textDisabled || subOut.none { it.isSelected }, isOffOption = true))
            addAll(subOut)
        }
        audioTracks = audioOut
        subtitleTracks = finalSubs
    }

    fun loadMediaAtIndex(index: Int, startPosOverride: Long? = null, preserveSubtitleReload: Boolean = false) {
        val target = queueVideos.getOrNull(index) ?: return
        scope.launch {
            val fresh = repository.getVideoByUri(target.uri) ?: target
            playbackError = null
            autoNextCountdownSec = null
            abPointA = null
            abPointB = null
            subtitleDelayMs = fresh.subtitleDelayMs

            val itemBuilder = MediaItem.Builder()
                .setUri(Uri.parse(fresh.uri))
                .setMediaId(fresh.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(fresh.displayTitle).build())

            val subUriStr = fresh.externalSubtitleUri
            if (!subUriStr.isNullOrBlank()) {
                val subMime = LocalMediaImporter.resolveSubtitleMimeType(fresh.externalSubtitleName ?: subUriStr)
                val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUriStr))
                    .setMimeType(subMime)
                    .setLabel(fresh.externalSubtitleName ?: "External Subtitle")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                itemBuilder.setSubtitleConfigurations(listOf(subConfig))
            }

            val savedPos = fresh.lastPositionMs
            val startPos = when {
                startPosOverride != null -> startPosOverride
                request.forceStartFromBeginning && index == request.startIndex -> 0L
                preferences.resumeBehavior == ResumeBehavior.AUTO_RESUME && fresh.isInProgress -> savedPos
                else -> 0L
            }

            resumePromptPosMs = if (
                startPosOverride == null &&
                !preserveSubtitleReload &&
                !request.forceStartFromBeginning &&
                preferences.resumeBehavior == ResumeBehavior.ASK &&
                fresh.isInProgress
            ) savedPos else null

            val speedToUse = fresh.preferredSpeed ?: preferences.defaultSpeed
            playbackSpeed = speedToUse
            rememberSpeedForVideo = fresh.preferredSpeed != null

            exoPlayer.setMediaItem(itemBuilder.build(), startPos)
            exoPlayer.playbackParameters = PlaybackParameters(speedToUse)
            exoPlayer.skipSilenceEnabled = skipSilence
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    // External subtitle picker
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && currentVideo != null) {
            val pos = exoPlayer.currentPosition
            scope.launch {
                repository.attachExternalSubtitle(currentVideo.uri, uri)
                onNotify("Subtitle loaded")
                loadMediaAtIndex(currentIndex, startPosOverride = pos, preserveSubtitleReload = true)
            }
        }
    }

    // Initial load & queue switch
    LaunchedEffect(request, currentIndex) {
        loadMediaAtIndex(currentIndex)
    }

    // Save progress helper
    fun persistCurrentProgress() {
        val uri = currentVideo?.uri ?: return
        val dur = exoPlayer.duration.takeIf { it > 0 } ?: currentVideo.durationMs
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        if (dur > 0L) {
            scope.launch { repository.saveProgress(uri, pos, dur) }
        }
    }

    // Player listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing && exoPlayer.playbackState != Player.STATE_IDLE) {
                    persistCurrentProgress()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                } else if (state == Player.STATE_ENDED) {
                    persistCurrentProgress()
                    if (sleepAtEndOfVideo) {
                        sleepAtEndOfVideo = false
                        onNotify("Sleep timer paused playback")
                    } else if (preferences.autoPlayNext && currentIndex < queueVideos.lastIndex) {
                        autoNextCountdownSec = 5
                        controlsVisible = true
                    } else {
                        controlsVisible = true
                    }
                }
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }

            override fun onTracksChanged(tracks: Tracks) {
                rebuildTrackOptions(tracks)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                runCatching { loudnessEnhancer?.release() }
                loudnessEnhancer = if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    runCatching {
                        LoudnessEnhancer(audioSessionId).apply {
                            setTargetGain(boostGainMb)
                            enabled = boostGainMb > 0
                        }
                    }.getOrNull()
                } else null
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: context.getString(R.string.error_playback_generic)
                controlsVisible = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            persistCurrentProgress()
            exoPlayer.removeListener(listener)
            runCatching { loudnessEnhancer?.release() }
            runCatching { mediaSession?.release() }
            exoPlayer.release()
        }
    }

    // Apply LoudnessEnhancer gain changes
    LaunchedEffect(boostGainMb, loudnessEnhancer) {
        runCatching {
            loudnessEnhancer?.setTargetGain(boostGainMb)
            loudnessEnhancer?.enabled = boostGainMb > 0
        }
    }

    // Immersive full-screen bars & keep screen on & cleanup brightness/orientation
    DisposableEffect(activity, view) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        screenBrightness = if (originalBrightness >= 0f) originalBrightness else 0.55f

        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        if (preferences.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let {
                val attrs = it.attributes
                attrs.screenBrightness = originalBrightness
                it.attributes = attrs
            }
            activity?.requestedOrientation = originalOrientation
        }
    }

    // Sync system bar visibility when controls toggle
    LaunchedEffect(controlsVisible, isInPipMode) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isInPipMode) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else if (controlsVisible && !isLocked) {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
            controller.show(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Pause on lifecycle stop unless entering PiP
    DisposableEffect(lifecycleOwner, isInPipMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                persistCurrentProgress()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) {
                    // Keep playing in PiP
                } else {
                    exoPlayer.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Periodic progress polling + A-B loop enforcement + periodic save
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isUserScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur

            // Enforce A-B loop repeat
            val a = abPointA
            val b = abPointB
            if (a != null && b != null && b > a + 300L && exoPlayer.currentPosition >= b) {
                exoPlayer.seekTo(a)
            }

            // Persist every ~5 seconds during playback
            tick++
            if (tick % 20 == 0 && exoPlayer.isPlaying) {
                persistCurrentProgress()
            }
            delay(250L)
        }
    }

    // Auto-hide controls after 3.5 seconds while playing
    LaunchedEffect(controlsVisible, isPlaying, interactionTick, isLocked, showAbLoopBar) {
        if (controlsVisible && isPlaying && !isLocked && !showAbLoopBar &&
            !showSpeedSheet && !showTracksSheet && !showAudioBoostSheet && !showSleepSheet && !showQueueSheet
        ) {
            delay(3600L)
            controlsVisible = false
        }
    }

    // Auto-hide unlock hint
    LaunchedEffect(showUnlockHint) {
        if (showUnlockHint) {
            delay(2500L)
            showUnlockHint = false
        }
    }

    // Auto-hide transient HUD hints (double tap, aspect banner, meters)
    LaunchedEffect(hudState.doubleTapText) {
        if (hudState.doubleTapText != null) {
            delay(750L)
            hudState = hudState.copy(doubleTapText = null)
        }
    }
    LaunchedEffect(hudState.aspectBanner) {
        if (hudState.aspectBanner != null) {
            delay(1000L)
            hudState = hudState.copy(aspectBanner = null)
        }
    }
    LaunchedEffect(autoNextCountdownSec) {
        val sec = autoNextCountdownSec
        if (sec != null) {
            if (sec <= 0) {
                autoNextCountdownSec = null
                if (currentIndex < queueVideos.lastIndex) {
                    currentIndex++
                }
            } else {
                delay(1000L)
                autoNextCountdownSec = sec - 1
            }
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepRemainingSec) {
        val sec = sleepRemainingSec
        if (sec != null) {
            if (sec <= 0) {
                sleepRemainingSec = null
                exoPlayer.pause()
                onNotify("Sleep timer paused playback")
            } else {
                delay(1000L)
                sleepRemainingSec = sec - 1
            }
        }
    }

    // Helper: Picture-in-Picture trigger & auto-enter params
    fun buildPipParams(autoEnter: Boolean): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val builder = PictureInPictureParams.Builder()
        if (videoSize != VideoSize.UNKNOWN && videoSize.width > 0 && videoSize.height > 0) {
            val rawRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
            val clamped = rawRatio.coerceIn(1f / 2.3f, 2.3f)
            val rational = Rational((clamped * 1000).toInt(), 1000)
            builder.setAspectRatio(rational)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter && preferences.pipOnLeave && isPlaying)
        }
        return builder.build()
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            val params = buildPipParams(autoEnter = true) ?: return
            runCatching { activity.enterPictureInPictureMode(params) }
                .onFailure { onNotify("Picture-in-Picture unavailable") }
        }
    }

    LaunchedEffect(videoSize, isPlaying, preferences.pipOnLeave) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            buildPipParams(autoEnter = true)?.let { params ->
                runCatching { activity.setPictureInPictureParams(params) }
            }
        }
    }

    // Handle back button cleanly
    BackHandler {
        if (isLocked) {
            showUnlockHint = true
        } else {
            persistCurrentProgress()
            onClose()
        }
    }

    fun adjustBrightnessBy(deltaFraction: Float) {
        val window = activity?.window ?: return
        val next = (screenBrightness + deltaFraction).coerceIn(0.02f, 1f)
        screenBrightness = next
        val attrs = window.attributes
        attrs.screenBrightness = next
        window.attributes = attrs
        hudState = hudState.copy(showBrightness = true, brightnessFraction = next, showVolume = false)
    }

    fun adjustVolumeBy(deltaFraction: Float) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
        val nextFrac = (currentVol + deltaFraction).coerceIn(0f, 1f)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (nextFrac * maxVol).toInt(), 0)
        hudState = hudState.copy(showVolume = true, volumeFraction = nextFrac, showBrightness = false)
    }

    fun cycleAspectRatio() {
        val all = AspectRatioMode.entries
        val next = all[(all.indexOf(aspectRatioMode) + 1) % all.size]
        aspectRatioMode = next
        hudState = hudState.copy(aspectBanner = next.label)
    }

    val seekDeltaMs = preferences.doubleTapSeekSeconds * 1000L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onGloballyPositioned { },
    ) {
        // Video Surface via Media3 PlayerView (full hardware decode + SubtitleView)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    keepScreenOn = preferences.keepScreenOn
                }
            },
            update = { pv ->
                pv.player = exoPlayer
                pv.keepScreenOn = preferences.keepScreenOn
                pv.resizeMode = when (aspectRatioMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                    AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                }
                pv.subtitleView?.apply {
                    val bgColor = when (subtitleBg) {
                        SubtitleBgOption.TRANSLUCENT -> AndroidColor.argb(165, 10, 12, 18)
                        SubtitleBgOption.SOLID -> AndroidColor.BLACK
                        SubtitleBgOption.OUTLINE -> AndroidColor.TRANSPARENT
                    }
                    val edgeType = if (subtitleBg == SubtitleBgOption.OUTLINE) {
                        CaptionStyleCompat.EDGE_TYPE_OUTLINE
                    } else {
                        CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                    }
                    setStyle(
                        CaptionStyleCompat(
                            AndroidColor.WHITE,
                            bgColor,
                            AndroidColor.TRANSPARENT,
                            edgeType,
                            AndroidColor.BLACK,
                            null,
                        )
                    )
                    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSize.scaleSp)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Gesture capture layer (disabled inside PiP mode)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Tap / double-tap / long-press 2x speed
                    .pointerInput(isLocked, seekDeltaMs, playbackSpeed) {
                        detectTapGestures(
                            onTap = {
                                if (isLocked) {
                                    showUnlockHint = !showUnlockHint
                                } else {
                                    controlsVisible = !controlsVisible
                                    interactionTick++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) {
                                    showUnlockHint = true
                                    return@detectTapGestures
                                }
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val fracX = offset.x / width
                                when {
                                    fracX < 0.34f -> {
                                        val next = (exoPlayer.currentPosition - seekDeltaMs).coerceAtLeast(0L)
                                        exoPlayer.seekTo(next)
                                        positionMs = next
                                        hudState = hudState.copy(doubleTapSide = -1, doubleTapText = "-${preferences.doubleTapSeekSeconds}s")
                                    }
                                    fracX > 0.66f -> {
                                        val dur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                                        val next = (exoPlayer.currentPosition + seekDeltaMs).coerceAtMost(dur)
                                        exoPlayer.seekTo(next)
                                        positionMs = next
                                        hudState = hudState.copy(doubleTapSide = 1, doubleTapText = "+${preferences.doubleTapSeekSeconds}s")
                                    }
                                    else -> {
                                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                        hudState = hudState.copy(
                                            doubleTapSide = 0,
                                            doubleTapText = if (exoPlayer.isPlaying) "Playing" else "Paused",
                                        )
                                    }
                                }
                                interactionTick++
                            },
                            onLongPress = {
                                if (!isLocked && exoPlayer.isPlaying) {
                                    exoPlayer.playbackParameters = PlaybackParameters(2.0f)
                                    hudState = hudState.copy(isSpeedBoosted = true)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (hudState.isSpeedBoosted) {
                                    exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
                                    hudState = hudState.copy(isSpeedBoosted = false)
                                }
                            },
                        )
                    }
                    // Vertical drag: left = brightness, right = volume
                    .pointerInput(isLocked) {
                        if (isLocked) return@pointerInput
                        var onLeftHalf = true
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                onLeftHalf = start.x < size.width / 2f
                            },
                            onVerticalDrag = { _, dragAmount ->
                                val delta = -dragAmount / (size.height * 0.72f).coerceAtLeast(1f)
                                if (onLeftHalf) adjustBrightnessBy(delta) else adjustVolumeBy(delta)
                            },
                            onDragEnd = {
                                hudState = hudState.copy(showBrightness = false, showVolume = false)
                            },
                            onDragCancel = {
                                hudState = hudState.copy(showBrightness = false, showVolume = false)
                            },
                        )
                    }
                    // Horizontal drag: smooth timeline scrubbing
                    .pointerInput(isLocked) {
                        if (isLocked) return@pointerInput
                        var startPos = 0L
                        var deltaAccum = 0L
                        detectHorizontalDragGestures(
                            onDragStart = {
                                startPos = exoPlayer.currentPosition
                                deltaAccum = 0L
                                isUserScrubbing = true
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val dur = exoPlayer.duration.takeIf { it > 0 } ?: 0L
                                if (dur > 0L) {
                                    val msPerPx = (minOf(dur, 180_000L) / size.width.toFloat().coerceAtLeast(1f))
                                    deltaAccum += (dragAmount * msPerPx).toLong()
                                    val target = (startPos + deltaAccum).coerceIn(0L, dur)
                                    positionMs = target
                                    hudState = hudState.copy(seekPreviewMs = target, seekDeltaMs = target - startPos)
                                }
                            },
                            onDragEnd = {
                                val target = hudState.seekPreviewMs
                                if (target != null) {
                                    exoPlayer.seekTo(target)
                                }
                                isUserScrubbing = false
                                hudState = hudState.copy(seekPreviewMs = null)
                            },
                            onDragCancel = {
                                isUserScrubbing = false
                                hudState = hudState.copy(seekPreviewMs = null)
                            },
                        )
                    }
                    // Two-finger pinch zoom to toggle Fill / Fit
                    .pointerInput(isLocked) {
                        if (isLocked) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.size >= 2) {
                                    val zoom = event.calculateZoom()
                                    if (zoom > 1.18f && aspectRatioMode != AspectRatioMode.ZOOM) {
                                        aspectRatioMode = AspectRatioMode.ZOOM
                                        hudState = hudState.copy(aspectBanner = "Zoom")
                                    } else if (zoom < 0.85f && aspectRatioMode != AspectRatioMode.FIT) {
                                        aspectRatioMode = AspectRatioMode.FIT
                                        hudState = hudState.copy(aspectBanner = "Fit")
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            )
        }

        // Buffering spinner
        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = AmberCoral,
                modifier = Modifier.align(Alignment.Center).size(46.dp),
            )
        }

        // Playback error card
        playbackError?.let { err ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xEE1A1E2A),
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Cannot play video", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { onClose() }) {
                        Text("Back to Library")
                    }
                }
            }
        }

        // Full custom overlay (hidden in PiP mode)
        if (!isInPipMode) {
            PlayerOverlay(
                visible = controlsVisible,
                isLocked = isLocked,
                showUnlockHint = showUnlockHint,
                currentVideo = currentVideo,
                queueIndex = currentIndex,
                queueSize = queueVideos.size,
                sourceLabel = request.sourceLabel,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                bufferedMs = bufferedMs,
                showRemainingTime = showRemainingTime,
                playbackSpeed = playbackSpeed,
                aspectRatioMode = aspectRatioMode,
                boostGainMb = boostGainMb,
                sleepRemainingSec = sleepRemainingSec,
                abPointA = abPointA,
                abPointB = abPointB,
                showAbLoopBar = showAbLoopBar,
                bookmarks = bookmarks,
                resumePromptPositionMs = resumePromptPosMs,
                autoNextCountdownSec = autoNextCountdownSec,
                nextVideoTitle = queueVideos.getOrNull(currentIndex + 1)?.displayTitle,
                hudState = hudState,
                onBack = {
                    persistCurrentProgress()
                    onClose()
                },
                onPlayPause = {
                    if (exoPlayer.playbackState == Player.STATE_ENDED) {
                        exoPlayer.seekTo(0L)
                        exoPlayer.play()
                        autoNextCountdownSec = null
                    } else if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    } else {
                        exoPlayer.play()
                    }
                    interactionTick++
                },
                onPrev = {
                    if (currentIndex > 0) {
                        persistCurrentProgress()
                        currentIndex--
                    }
                    interactionTick++
                },
                onNext = {
                    if (currentIndex < queueVideos.lastIndex) {
                        persistCurrentProgress()
                        currentIndex++
                    }
                    interactionTick++
                },
                onSeekTo = { target ->
                    exoPlayer.seekTo(target)
                    positionMs = target
                    interactionTick++
                },
                onSeekChangeLive = { liveMs ->
                    isUserScrubbing = true
                    positionMs = liveMs
                    interactionTick++
                },
                onSeekFinished = { targetMs ->
                    exoPlayer.seekTo(targetMs)
                    isUserScrubbing = false
                    interactionTick++
                },
                onToggleRemainingTime = {
                    showRemainingTime = !showRemainingTime
                    interactionTick++
                },
                onToggleFavorite = {
                    currentVideo?.let { v ->
                        scope.launch { repository.toggleFavorite(v) }
                    }
                    interactionTick++
                },
                onAddBookmark = {
                    exoPlayer.pause()
                    showBookmarkDialog = true
                },
                onToggleRotation = {
                    isLandscapeForced = !isLandscapeForced
                    activity?.requestedOrientation = if (isLandscapeForced) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    interactionTick++
                },
                onEnterPip = { enterPip() },
                onToggleLock = {
                    isLocked = !isLocked
                    showUnlockHint = isLocked
                    controlsVisible = !isLocked
                },
                onOpenSpeedSheet = { showSpeedSheet = true },
                onOpenSubtitlesSheet = {
                    tracksSheetInitialTab = 0
                    showTracksSheet = true
                },
                onOpenAudioSheet = {
                    tracksSheetInitialTab = 1
                    showTracksSheet = true
                },
                onOpenAudioBoostSheet = { showAudioBoostSheet = true },
                onOpenSleepTimerSheet = { showSleepSheet = true },
                onOpenQueueSheet = {
                    queueSheetInitialTab = 0
                    showQueueSheet = true
                },
                onOpenBookmarksSheet = {
                    queueSheetInitialTab = 1
                    showQueueSheet = true
                },
                onCycleAspectRatio = {
                    cycleAspectRatio()
                    interactionTick++
                },
                onToggleAbBar = { showAbLoopBar = !showAbLoopBar },
                onSetAbPointA = {
                    abPointA = exoPlayer.currentPosition
                    onNotify("Loop start A set at ${formatDuration(abPointA ?: 0L)}")
                },
                onSetAbPointB = {
                    val pos = exoPlayer.currentPosition
                    if (abPointA != null && pos <= abPointA!!) {
                        onNotify("Point B must be after Point A")
                    } else {
                        abPointB = pos
                        onNotify("Loop end B set at ${formatDuration(pos)}")
                    }
                },
                onClearAbLoop = {
                    abPointA = null
                    abPointB = null
                    onNotify("A–B loop cleared")
                },
                onShowMediaInfo = { showInfoDialog = true },
                onResumeFromPrompt = {
                    val target = resumePromptPosMs ?: 0L
                    exoPlayer.seekTo(target)
                    resumePromptPosMs = null
                },
                onRestartFromPrompt = {
                    exoPlayer.seekTo(0L)
                    resumePromptPosMs = null
                },
                onCancelAutoNext = { autoNextCountdownSec = null },
                onReplayFinished = {
                    autoNextCountdownSec = null
                    exoPlayer.seekTo(0L)
                    exoPlayer.play()
                },
            )
        }
    }

    // Player bottom sheets & dialogs
    if (showSpeedSheet) {
        SpeedControlSheet(
            currentSpeed = playbackSpeed,
            skipSilence = skipSilence,
            rememberForVideo = rememberSpeedForVideo,
            onSpeedChange = { speed ->
                val clamped = ((speed * 20).toInt() / 20f).coerceIn(0.25f, 3.0f)
                playbackSpeed = clamped
                exoPlayer.playbackParameters = PlaybackParameters(clamped)
                if (rememberSpeedForVideo && currentVideo != null) {
                    scope.launch { repository.setPreferredSpeed(currentVideo.uri, clamped) }
                }
            },
            onSkipSilenceToggle = { enabled ->
                skipSilence = enabled
                exoPlayer.skipSilenceEnabled = enabled
            },
            onRememberToggle = { remember ->
                rememberSpeedForVideo = remember
                currentVideo?.let { v ->
                    scope.launch {
                        repository.setPreferredSpeed(v.uri, if (remember) playbackSpeed else null)
                    }
                }
            },
            onDismiss = { showSpeedSheet = false },
        )
    }

    if (showTracksSheet) {
        TrackAndSubtitleSheet(
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            externalSubtitleName = currentVideo?.externalSubtitleName,
            subtitleSize = subtitleSize,
            subtitleBg = subtitleBg,
            subtitleDelayMs = subtitleDelayMs,
            initialTab = tracksSheetInitialTab,
            onSelectAudio = { opt ->
                val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex) ?: return@TrackAndSubtitleSheet
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex))
                    .build()
                showTracksSheet = false
            },
            onSelectSubtitle = { opt ->
                if (opt.isOffOption) {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                } else {
                    val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex) ?: return@TrackAndSubtitleSheet
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex))
                        .build()
                }
                showTracksSheet = false
            },
            onLoadExternalSubtitle = {
                subtitlePickerLauncher.launch(arrayOf("*/*"))
            },
            onClearExternalSubtitle = {
                val pos = exoPlayer.currentPosition
                currentVideo?.let { v ->
                    scope.launch {
                        repository.clearExternalSubtitle(v.uri)
                        loadMediaAtIndex(currentIndex, startPosOverride = pos, preserveSubtitleReload = true)
                    }
                }
            },
            onSubtitleSizeChange = { size ->
                subtitleSize = size
                onSubtitleSizePrefChange(size)
            },
            onSubtitleBgChange = { bg ->
                subtitleBg = bg
                onSubtitleBgPrefChange(bg)
            },
            onSubtitleDelayChange = { delay ->
                subtitleDelayMs = delay
                currentVideo?.let { v ->
                    scope.launch { repository.setSubtitleDelay(v.uri, delay) }
                }
            },
            onDismiss = { showTracksSheet = false },
        )
    }

    if (showAudioBoostSheet) {
        AudioBoostSheet(
            boostGainMb = boostGainMb,
            onBoostChange = { boostGainMb = it },
            onDismiss = { showAudioBoostSheet = false },
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            remainingSeconds = sleepRemainingSec,
            stopAtEndOfVideo = sleepAtEndOfVideo,
            onSelectOption = { mins ->
                when (mins) {
                    0 -> {
                        sleepRemainingSec = null
                        sleepAtEndOfVideo = false
                    }
                    -1 -> {
                        sleepRemainingSec = null
                        sleepAtEndOfVideo = true
                        onNotify("Will pause at end of video")
                    }
                    else -> {
                        sleepAtEndOfVideo = false
                        sleepRemainingSec = mins * 60
                        onNotify("Sleep timer set for $mins min")
                    }
                }
            },
            onDismiss = { showSleepSheet = false },
        )
    }

    if (showQueueSheet) {
        QueueAndBookmarksSheet(
            queueVideos = queueVideos,
            currentIndex = currentIndex,
            bookmarks = bookmarks,
            initialTab = queueSheetInitialTab,
            onSelectQueueIndex = { idx ->
                persistCurrentProgress()
                currentIndex = idx
            },
            onJumpToBookmark = { bmPos ->
                exoPlayer.seekTo(bmPos)
                positionMs = bmPos
            },
            onAddBookmarkClick = {
                showQueueSheet = false
                showBookmarkDialog = true
            },
            onDeleteBookmark = { bm ->
                scope.launch { repository.deleteBookmark(bm.id) }
            },
            onDismiss = { showQueueSheet = false },
        )
    }

    if (showBookmarkDialog && currentVideo != null) {
        val bmPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        AddBookmarkDialog(
            positionMs = bmPos,
            onConfirm = { note ->
                scope.launch {
                    repository.addBookmark(currentVideo.uri, bmPos, note)
                    onNotify("Bookmark saved at ${formatDuration(bmPos)}")
                }
            },
            onDismiss = { showBookmarkDialog = false },
        )
    }

    if (showInfoDialog && currentVideo != null) {
        VideoInfoDialog(
            video = currentVideo.copy(
                durationMs = if (durationMs > 0) durationMs else currentVideo.durationMs,
                width = if (videoSize.width > 0) videoSize.width else currentVideo.width,
                height = if (videoSize.height > 0) videoSize.height else currentVideo.height,
            ),
            onDismiss = { showInfoDialog = false },
        )
    }
}
