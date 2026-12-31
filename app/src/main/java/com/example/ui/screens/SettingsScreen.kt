package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ResumeBehavior
import com.example.data.model.SEEK_DURATION_OPTIONS
import com.example.data.model.SubtitleBgOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.UserPreferences
import com.example.ui.theme.MonoTimeStyle
import com.example.ui.theme.ThemeMode
import com.example.util.formatFileSize

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    thumbnailCacheSizeBytes: Long,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onDoubleTapSeekChange: (Int) -> Unit,
    onResumeBehaviorChange: (ResumeBehavior) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onPipOnLeaveChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onSubtitleSizeChange: (SubtitleSizeOption) -> Unit,
    onSubtitleBgChange: (SubtitleBgOption) -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClearHistory by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Playback, gestures, subtitles & offline privacy",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Appearance
            item {
                SettingsSectionCard(icon = Icons.Filled.Palette, title = "Appearance") {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.DARK to "Obsidian Dark",
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Warm Light",
                        ).forEach { (mode, label) ->
                            VeloxSelectChip(
                                label = label,
                                selected = preferences.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                            )
                        }
                    }
                }
            }

            // Playback & Gestures
            item {
                SettingsSectionCard(icon = Icons.Filled.PlayCircle, title = "Playback & Gestures") {
                    Text("Default Speed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            VeloxSelectChip(
                                label = "${speed}×",
                                selected = kotlin.math.abs(preferences.defaultSpeed - speed) < 0.04f,
                                onClick = { onDefaultSpeedChange(speed) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Double-Tap Seek Step", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SEEK_DURATION_OPTIONS.forEach { sec ->
                            VeloxSelectChip(
                                label = "${sec}s",
                                selected = preferences.doubleTapSeekSeconds == sec,
                                onClick = { onDoubleTapSeekChange(sec) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Resume Playback", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResumeBehavior.entries.forEach { behavior ->
                            VeloxSelectChip(
                                label = behavior.label,
                                selected = preferences.resumeBehavior == behavior,
                                onClick = { onResumeBehaviorChange(behavior) },
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))
                    SettingsToggleRow(
                        title = "Auto-play next video",
                        subtitle = "5-second countdown between queue items",
                        checked = preferences.autoPlayNext,
                        onCheckedChange = onAutoPlayNextChange,
                    )
                    SettingsToggleRow(
                        title = "Picture-in-Picture on exit",
                        subtitle = "Shrink into floating window when switching apps",
                        checked = preferences.pipOnLeave,
                        onCheckedChange = onPipOnLeaveChange,
                    )
                    SettingsToggleRow(
                        title = "Keep screen awake",
                        subtitle = "Prevent dimming during video playback",
                        checked = preferences.keepScreenOn,
                        onCheckedChange = onKeepScreenOnChange,
                    )
                }
            }

            // Subtitles
            item {
                SettingsSectionCard(icon = Icons.Filled.Subtitles, title = "Subtitles") {
                    Text("Default Text Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleSizeOption.entries.forEach { size ->
                            VeloxSelectChip(
                                label = size.label,
                                selected = preferences.subtitleSize == size,
                                onClick = { onSubtitleSizeChange(size) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Caption Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleBgOption.entries.forEach { bg ->
                            VeloxSelectChip(
                                label = bg.label,
                                selected = preferences.subtitleBg == bg,
                                onClick = { onSubtitleBgChange(bg) },
                            )
                        }
                    }
                }
            }

            // Storage & History
            item {
                SettingsSectionCard(icon = Icons.Filled.DeleteSweep, title = "Storage & History") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { confirmClearHistory = true }
                            .padding(vertical = 10.dp)
                            .testTag("settings_clear_history"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Clear Watch History", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Resets resume progress and recently played timestamps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onClearCache)
                            .padding(vertical = 10.dp)
                            .testTag("settings_clear_cache"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Clear Thumbnail Cache", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Removes locally generated preview frames",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (thumbnailCacheSizeBytes > 0) formatFileSize(thumbnailCacheSizeBytes) else "0 KB",
                            style = MonoTimeStyle,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            // Offline & Privacy Info
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Velox Player • 100% Offline",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "No internet permission, no accounts, no analytics, and zero broad storage permissions. All playback, metadata, thumbnails, bookmarks, and playlists stay strictly on your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear Watch History?") },
            text = { Text("This resets saved resume positions and watched statuses for all videos. Your videos and playlists remain untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        confirmClearHistory = false
                    },
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            content()
        }
    }
}

@Composable
private fun VeloxSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = Color.White,
        ),
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
