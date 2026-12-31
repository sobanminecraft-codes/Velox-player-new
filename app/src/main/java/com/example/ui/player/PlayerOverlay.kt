package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.VideoEntity
import com.example.data.model.AspectRatioMode
import com.example.ui.theme.AmberCoral
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MonoTimeStyle
import com.example.util.formatDuration
import com.example.util.formatTimeDelta
import java.util.Locale

data class GestureHudState(
    val showBrightness: Boolean = false,
    val brightnessFraction: Float = 0.5f,
    val showVolume: Boolean = false,
    val volumeFraction: Float = 0.5f,
    val seekPreviewMs: Long? = null,
    val seekDeltaMs: Long = 0L,
    val doubleTapText: String? = null,
    val doubleTapSide: Int = 0, // -1 left, 0 center, 1 right
    val isSpeedBoosted: Boolean = false,
    val aspectBanner: String? = null,
)

@Composable
fun PlayerOverlay(
    visible: Boolean,
    isLocked: Boolean,
    showUnlockHint: Boolean,
    currentVideo: VideoEntity?,
    queueIndex: Int,
    queueSize: Int,
    sourceLabel: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    showRemainingTime: Boolean,
    playbackSpeed: Float,
    aspectRatioMode: AspectRatioMode,
    boostGainMb: Int,
    sleepRemainingSec: Int?,
    abPointA: Long?,
    abPointB: Long?,
    showAbLoopBar: Boolean,
    bookmarks: List<BookmarkEntity>,
    resumePromptPositionMs: Long?,
    autoNextCountdownSec: Int?,
    nextVideoTitle: String?,
    hudState: GestureHudState,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekChangeLive: (Long) -> Unit,
    onSeekFinished: (Long) -> Unit,
    onToggleRemainingTime: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddBookmark: () -> Unit,
    onToggleRotation: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleLock: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenSubtitlesSheet: () -> Unit,
    onOpenAudioSheet: () -> Unit,
    onOpenAudioBoostSheet: () -> Unit,
    onOpenSleepTimerSheet: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenBookmarksSheet: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleAbBar: () -> Unit,
    onSetAbPointA: () -> Unit,
    onSetAbPointB: () -> Unit,
    onClearAbLoop: () -> Unit,
    onShowMediaInfo: () -> Unit,
    onResumeFromPrompt: () -> Unit,
    onRestartFromPrompt: () -> Unit,
    onCancelAutoNext: () -> Unit,
    onReplayFinished: () -> Unit,
) {
    var moreMenuExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Gesture HUD: Double-tap ripple pills
        AnimatedVisibility(
            visible = hudState.doubleTapText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(
                    when {
                        hudState.doubleTapSide < 0 -> Alignment.CenterStart
                        hudState.doubleTapSide > 0 -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                )
                .padding(horizontal = 36.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, AmberCoral.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = when {
                            hudState.doubleTapSide < 0 -> Icons.Filled.FastRewind
                            hudState.doubleTapSide > 0 -> Icons.Filled.FastForward
                            isPlaying -> Icons.Filled.PlayArrow
                            else -> Icons.Filled.Pause
                        },
                        contentDescription = null,
                        tint = AmberCoral,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = hudState.doubleTapText.orEmpty(),
                        style = MonoTimeStyle,
                        color = Color.White,
                    )
                }
            }
        }

        // Gesture HUD: Brightness / Volume vertical bars
        AnimatedVisibility(
            visible = hudState.showBrightness,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 28.dp),
        ) {
            VerticalMeterHud(
                icon = Icons.Filled.BrightnessHigh,
                fraction = hudState.brightnessFraction,
                accent = Color(0xFFFFB86C),
            )
        }
        AnimatedVisibility(
            visible = hudState.showVolume,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 28.dp),
        ) {
            VerticalMeterHud(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                fraction = hudState.volumeFraction,
                accent = GlacierCyan,
            )
        }

        // Gesture HUD: Horizontal scrub seek preview
        AnimatedVisibility(
            visible = hudState.seekPreviewMs != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val target = hudState.seekPreviewMs ?: 0L
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, AmberCoral.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatDuration(target),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoTimeStyle.fontFamily),
                        color = Color.White,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatTimeDelta(hudState.seekDeltaMs),
                        style = MonoTimeStyle,
                        color = AmberCoral,
                    )
                }
            }
        }

        // Gesture HUD: Hold-for-2x speed pill
        AnimatedVisibility(
            visible = hudState.isSpeedBoosted,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 18.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = AmberCoral.copy(alpha = 0.92f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("2.0× Speed", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }

        // Gesture HUD: Aspect ratio banner
        AnimatedVisibility(
            visible = hudState.aspectBanner != null && !hudState.isSpeedBoosted,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Text(
                    text = hudState.aspectBanner.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        // Locked state unlock icon
        if (isLocked) {
            AnimatedVisibility(
                visible = showUnlockHint,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 18.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, AmberCoral),
                    modifier = Modifier.clickable(onClick = onToggleLock),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = stringResource(R.string.cd_unlock), tint = AmberCoral, modifier = Modifier.size(20.dp))
                        Text("Unlock", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
            return@Box
        }

        // Main transport controls overlay
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.78f),
                            0.28f to Color.Black.copy(alpha = 0.16f),
                            0.68f to Color.Black.copy(alpha = 0.22f),
                            1f to Color.Black.copy(alpha = 0.86f),
                        )
                    ),
            ) {
                // TOP BAR
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = currentVideo?.displayTitle ?: "Video",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (queueSize > 1) "${queueIndex + 1} / $queueSize • $sourceLabel" else sourceLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (sleepRemainingSec != null && sleepRemainingSec > 0) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = AmberCoral.copy(alpha = 0.85f),
                                ) {
                                    Text(
                                        text = formatDuration(sleepRemainingSec * 1000L),
                                        style = MonoTimeStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (currentVideo != null) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (currentVideo.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (currentVideo.isFavorite) AmberCoral else Color.White,
                            )
                        }
                    }
                    IconButton(onClick = onAddBookmark, modifier = Modifier.testTag("player_bookmark_button")) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = stringResource(R.string.cd_bookmark), tint = Color.White)
                    }
                    IconButton(onClick = onToggleRotation) {
                        Icon(Icons.Filled.ScreenRotation, contentDescription = stringResource(R.string.cd_rotate), tint = Color.White)
                    }
                    IconButton(onClick = onEnterPip, modifier = Modifier.testTag("player_pip_button")) {
                        Icon(Icons.Filled.PictureInPictureAlt, contentDescription = stringResource(R.string.cd_pip), tint = Color.White)
                    }
                    Box {
                        IconButton(onClick = { moreMenuExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = Color.White)
                        }
                        DropdownMenu(expanded = moreMenuExpanded, onDismissRequest = { moreMenuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Audio Boost (${100 + boostGainMb / 12}%)") },
                                leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
                                onClick = { moreMenuExpanded = false; onOpenAudioBoostSheet() },
                            )
                            DropdownMenuItem(
                                text = { Text("Sleep Timer") },
                                leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                                onClick = { moreMenuExpanded = false; onOpenSleepTimerSheet() },
                            )
                            DropdownMenuItem(
                                text = { Text("A–B Loop Repeat") },
                                leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null) },
                                onClick = { moreMenuExpanded = false; onToggleAbBar() },
                            )
                            DropdownMenuItem(
                                text = { Text("Bookmarks (${bookmarks.size})") },
                                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, contentDescription = null) },
                                onClick = { moreMenuExpanded = false; onOpenBookmarksSheet() },
                            )
                            DropdownMenuItem(
                                text = { Text("Media Info") },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = { moreMenuExpanded = false; onShowMediaInfo() },
                            )
                        }
                    }
                }

                // CENTER TRANSPORT CONTROLS
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(52.dp).clip(CircleShape).clickable(enabled = queueIndex > 0, onClick = onPrev),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_previous_video),
                                tint = if (queueIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = AmberCoral,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPlayPause)
                            .testTag("player_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color.White,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(52.dp).clip(CircleShape).clickable(enabled = queueIndex < queueSize - 1, onClick = onNext),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_video),
                                tint = if (queueIndex < queueSize - 1) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }

                // BOTTOM CONTROLS
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (showAbLoopBar) {
                        AbLoopFloatingBar(
                            pointAMs = abPointA,
                            pointBMs = abPointB,
                            onSetA = onSetAbPointA,
                            onSetB = onSetAbPointB,
                            onClear = onClearAbLoop,
                            onClose = onToggleAbBar,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                        )
                    }

                    // Timeline row with bookmark markers and A-B highlight
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatDuration(positionMs),
                            style = MonoTimeStyle,
                            color = Color.White,
                            modifier = Modifier.width(56.dp),
                        )
                        Box(modifier = Modifier.weight(1f).height(36.dp), contentAlignment = Alignment.Center) {
                            val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
                            val sliderVal = (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                            // Bookmark & A-B overlay line
                            Canvas(modifier = Modifier.fillMaxWidth().height(12.dp).padding(horizontal = 8.dp)) {
                                // Buffered track
                                val bufFrac = (bufferedMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                                drawLine(
                                    color = Color.White.copy(alpha = 0.25f),
                                    start = Offset(0f, size.height / 2f),
                                    end = Offset(size.width * bufFrac, size.height / 2f),
                                    strokeWidth = 4.dp.toPx(),
                                )
                                // A-B loop segment
                                if (abPointA != null && abPointB != null && abPointB > abPointA) {
                                    val startX = size.width * (abPointA.toFloat() / safeDuration).coerceIn(0f, 1f)
                                    val endX = size.width * (abPointB.toFloat() / safeDuration).coerceIn(0f, 1f)
                                    drawLine(
                                        color = GlacierCyan,
                                        start = Offset(startX, size.height / 2f),
                                        end = Offset(endX, size.height / 2f),
                                        strokeWidth = 6.dp.toPx(),
                                    )
                                }
                                // Bookmark dots
                                bookmarks.forEach { bm ->
                                    val bx = size.width * (bm.positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                                    drawCircle(
                                        color = GlacierCyan,
                                        radius = 4.dp.toPx(),
                                        center = Offset(bx, size.height / 2f),
                                    )
                                }
                            }
                            Slider(
                                value = sliderVal,
                                onValueChange = { frac -> onSeekChangeLive((frac * safeDuration).toLong()) },
                                onValueChangeFinished = { onSeekFinished(positionMs) },
                                colors = SliderDefaults.colors(
                                    thumbColor = AmberCoral,
                                    activeTrackColor = AmberCoral,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            text = if (showRemainingTime && durationMs > positionMs) {
                                "-${formatDuration(durationMs - positionMs)}"
                            } else {
                                formatDuration(durationMs)
                            },
                            style = MonoTimeStyle,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onToggleRemainingTime)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    // Bottom Action Rail
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerPillButton(
                            icon = Icons.Filled.Lock,
                            label = "Lock",
                            onClick = onToggleLock,
                        )
                        PlayerPillButton(
                            icon = Icons.Filled.Speed,
                            label = String.format(Locale.US, "%.2g×", playbackSpeed),
                            isActive = kotlin.math.abs(playbackSpeed - 1.0f) > 0.05f,
                            onClick = onOpenSpeedSheet,
                        )
                        PlayerPillButton(
                            icon = Icons.Filled.Subtitles,
                            label = "Subs",
                            isActive = !currentVideo?.externalSubtitleUri.isNullOrBlank(),
                            onClick = onOpenSubtitlesSheet,
                        )
                        PlayerPillButton(
                            icon = Icons.Filled.GraphicEq,
                            label = "Audio",
                            isActive = boostGainMb > 0,
                            onClick = onOpenAudioSheet,
                        )
                        PlayerPillButton(
                            icon = Icons.Filled.Repeat,
                            label = "A–B",
                            isActive = abPointA != null || abPointB != null,
                            onClick = onToggleAbBar,
                        )
                        PlayerPillButton(
                            icon = Icons.Filled.AspectRatio,
                            label = aspectRatioMode.label,
                            isActive = aspectRatioMode != AspectRatioMode.FIT,
                            onClick = onCycleAspectRatio,
                        )
                        PlayerPillButton(
                            icon = Icons.AutoMirrored.Filled.QueueMusic,
                            label = "Queue",
                            onClick = onOpenQueueSheet,
                        )
                    }
                }
            }
        }

        // Resume prompt floating banner
        AnimatedVisibility(
            visible = resumePromptPositionMs != null && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 112.dp, start = 16.dp, end = 16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEE141824),
                border = BorderStroke(1.dp, AmberCoral.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Resume at ${formatDuration(resumePromptPositionMs ?: 0L)}?",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                    TextButton(onClick = onResumeFromPrompt) {
                        Text("Resume", color = AmberCoral)
                    }
                    TextButton(onClick = onRestartFromPrompt) {
                        Text("Start Over", color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
        }

        // Auto-next end-of-video countdown card
        AnimatedVisibility(
            visible = autoNextCountdownSec != null && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xEE131722),
                border = BorderStroke(1.dp, AmberCoral.copy(alpha = 0.65f)),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Up Next in ${autoNextCountdownSec ?: 0}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberCoral,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = nextVideoTitle ?: "Next Video",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = onCancelAutoNext) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                        }
                        TextButton(onClick = onReplayFinished) {
                            Icon(Icons.Filled.Replay, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Replay", color = Color.White)
                        }
                        Button(
                            onClick = onNext,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberCoral, contentColor = Color.White),
                        ) {
                            Text("Play Now")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalMeterHud(
    icon: ImageVector,
    fraction: Float,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent),
                )
            }
            Text(
                text = "${(fraction * 100).toInt()}%",
                style = MonoTimeStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun PlayerPillButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) AmberCoral.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, if (isActive) AmberCoral else Color.White.copy(alpha = 0.16f)),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) AmberCoral else Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) AmberCoral else Color.White,
            )
        }
    }
}
