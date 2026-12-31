package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BookmarkEntity
import com.example.data.local.VideoEntity
import com.example.data.model.PLAYBACK_SPEED_PRESETS
import com.example.data.model.SLEEP_TIMER_MINUTES
import com.example.data.model.SubtitleBgOption
import com.example.data.model.SubtitleSizeOption
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.theme.MonoTimeStyle
import com.example.util.formatDuration
import java.util.Locale

data class TrackOption(
    val id: String,
    val label: String,
    val subLabel: String = "",
    val isSelected: Boolean = false,
    val groupIndex: Int = -1,
    val trackIndex: Int = -1,
    val isOffOption: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeedControlSheet(
    currentSpeed: Float,
    skipSilence: Boolean,
    rememberForVideo: Boolean,
    onSpeedChange: (Float) -> Unit,
    onSkipSilenceToggle: (Boolean) -> Unit,
    onRememberToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2f×", currentSpeed),
                        style = MonoTimeStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSpeedChange((currentSpeed - 0.1f).coerceIn(0.25f, 3.0f)) }) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease speed")
                }
                Slider(
                    value = currentSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.25f..3.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onSpeedChange((currentSpeed + 0.1f).coerceIn(0.25f, 3.0f)) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase speed")
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PLAYBACK_SPEED_PRESETS.forEach { preset ->
                    val selected = kotlin.math.abs(currentSpeed - preset) < 0.04f
                    FilterChip(
                        selected = selected,
                        onClick = { onSpeedChange(preset) },
                        label = {
                            Text(
                                text = if (preset == preset.toInt().toFloat()) "${preset.toInt()}.0×"
                                else "${preset}×",
                                style = MonoTimeStyle,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Skip Silence", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Automatically fast-forward silent gaps",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = skipSilence, onCheckedChange = onSkipSilenceToggle)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Remember for this video", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Restore this speed next time you watch",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = rememberForVideo, onCheckedChange = onRememberToggle)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrackAndSubtitleSheet(
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    externalSubtitleName: String?,
    subtitleSize: SubtitleSizeOption,
    subtitleBg: SubtitleBgOption,
    subtitleDelayMs: Long,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onClearExternalSubtitle: () -> Unit,
    onSubtitleSizeChange: (SubtitleSizeOption) -> Unit,
    onSubtitleBgChange: (SubtitleBgOption) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onDismiss: () -> Unit,
    initialTab: Int = 0,
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
            TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Subtitles") },
                    icon = { Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Audio Tracks") },
                    icon = { Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { Spacer(Modifier.height(10.dp)) }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onLoadExternalSubtitle,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = Color(0xFF041C2B)),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Load .SRT / .VTT / .ASS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (externalSubtitleName != null) {
                                OutlinedButton(
                                    onClick = onClearExternalSubtitle,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(46.dp),
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                        if (externalSubtitleName != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "External: $externalSubtitleName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    item {
                        Text(
                            text = "Tracks",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(subtitleTracks, key = { it.id }) { track ->
                        TrackOptionRow(track = track, onClick = { onSelectSubtitle(track) })
                    }

                    item {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                        Text(text = "Subtitle Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SubtitleSizeOption.entries.forEach { size ->
                                FilterChip(
                                    selected = size == subtitleSize,
                                    onClick = { onSubtitleSizeChange(size) },
                                    label = { Text(size.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(text = "Subtitle Background", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SubtitleBgOption.entries.forEach { bg ->
                                FilterChip(
                                    selected = bg == subtitleBg,
                                    onClick = { onSubtitleBgChange(bg) },
                                    label = { Text(bg.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Sync Delay", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = String.format(Locale.US, "%+.1fs", subtitleDelayMs / 1000f),
                                style = MonoTimeStyle,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSubtitleDelayChange((subtitleDelayMs - 500L).coerceIn(-5000L, 5000L)) }) {
                                Icon(Icons.Filled.Remove, contentDescription = "Earlier")
                            }
                            Slider(
                                value = subtitleDelayMs.toFloat(),
                                onValueChange = { onSubtitleDelayChange(it.toLong()) },
                                valueRange = -5000f..5000f,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onSubtitleDelayChange((subtitleDelayMs + 500L).coerceIn(-5000L, 5000L)) }) {
                                Icon(Icons.Filled.Add, contentDescription = "Later")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (audioTracks.isEmpty()) {
                        item {
                            Text(
                                text = "No selectable alternate audio tracks found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    } else {
                        items(audioTracks, key = { it.id }) { track ->
                            TrackOptionRow(track = track, onClick = { onSelectAudio(track) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackOptionRow(track: TrackOption, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (track.isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (track.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = track.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                if (track.subLabel.isNotBlank()) {
                    Text(text = track.subLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (track.isSelected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioBoostSheet(
    boostGainMb: Int, // 0..1200 millibels (0..+12 dB)
    onBoostChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val percent = 100 + (boostGainMb / 12)
    val db = boostGainMb / 100f
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Audio Boost & Loudness", style = MaterialTheme.typography.titleLarge)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = String.format(Locale.US, "%d%% (+%.1f dB)", percent, db),
                        style = MonoTimeStyle,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Boost quiet dialogue and movies using hardware loudness enhancement.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Slider(
                value = boostGainMb.toFloat(),
                onValueChange = { onBoostChange(it.toInt()) },
                valueRange = 0f..1200f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Normal" to 0, "+3 dB" to 300, "+6 dB" to 600, "+12 dB" to 1200).forEach { (label, value) ->
                    FilterChip(
                        selected = kotlin.math.abs(boostGainMb - value) < 40,
                        onClick = { onBoostChange(value) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingSeconds: Int?,
    stopAtEndOfVideo: Boolean,
    onSelectOption: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
            }
            if (remainingSeconds != null && remainingSeconds > 0) {
                Text(
                    text = "Pausing in ${formatDuration(remainingSeconds * 1000L)}",
                    style = MonoTimeStyle,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            } else if (stopAtEndOfVideo) {
                Text(
                    text = "Will pause when the current video ends",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 6.dp))
            SLEEP_TIMER_MINUTES.forEach { mins ->
                val label = when (mins) {
                    0 -> "Off"
                    -1 -> "End of current video"
                    else -> "$mins minutes"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectOption(mins); onDismiss() }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    val selected = (mins == 0 && remainingSeconds == null && !stopAtEndOfVideo) ||
                        (mins == -1 && stopAtEndOfVideo)
                    if (selected) {
                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueAndBookmarksSheet(
    queueVideos: List<VideoEntity>,
    currentIndex: Int,
    bookmarks: List<BookmarkEntity>,
    onSelectQueueIndex: (Int) -> Unit,
    onJumpToBookmark: (Long) -> Unit,
    onAddBookmarkClick: () -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onDismiss: () -> Unit,
    initialTab: Int = 0,
) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text("Up Next (${queueVideos.size})") },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("Bookmarks (${bookmarks.size})") },
                )
            }

            if (tab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(queueVideos, key = { idx, v -> "${idx}_${v.uri}" }) { idx, video ->
                        val isPlayingNow = idx == currentIndex
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPlayingNow) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isPlayingNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectQueueIndex(idx); onDismiss() },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VideoThumbnailBox(
                                    video = video,
                                    modifier = Modifier.width(86.dp).aspectRatio(16f / 9f),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.displayTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (isPlayingNow) "Now playing" else formatDuration(video.durationMs),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isPlayingNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isPlayingNow) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Button(
                        onClick = onAddBookmarkClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Bookmark at Current Time")
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (bookmarks.isEmpty()) {
                            item {
                                Text(
                                    text = "Save favorite scenes or chapter points to jump back instantly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp),
                                )
                            }
                        } else {
                            items(bookmarks, key = { it.id }) { bm ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onJumpToBookmark(bm.positionMs); onDismiss() },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = formatDuration(bm.positionMs),
                                                style = MonoTimeStyle,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = bm.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IconButton(onClick = { onDeleteBookmark(bm) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete bookmark", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddBookmarkDialog(
    positionMs: Long,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bookmark at ${formatDuration(positionMs)}") },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note or chapter title") },
                placeholder = { Text("Best scene, key takeaway…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(note.ifBlank { "Bookmark ${formatDuration(positionMs)}" }); onDismiss() }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AbLoopFloatingBar(
    pointAMs: Long?,
    pointBMs: Long?,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE6131722),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
            TextButton(onClick = onSetA) {
                Text(
                    text = if (pointAMs != null) "A: ${formatDuration(pointAMs)}" else "Set A",
                    style = MonoTimeStyle,
                    color = if (pointAMs != null) MaterialTheme.colorScheme.secondary else Color.White,
                )
            }
            TextButton(onClick = onSetB) {
                Text(
                    text = if (pointBMs != null) "B: ${formatDuration(pointBMs)}" else "Set B",
                    style = MonoTimeStyle,
                    color = if (pointBMs != null) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
            if (pointAMs != null || pointBMs != null) {
                TextButton(onClick = onClear) {
                    Text("Clear", color = Color.White.copy(alpha = 0.8f))
                }
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close A-B loop", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
            }
        }
    }
}
